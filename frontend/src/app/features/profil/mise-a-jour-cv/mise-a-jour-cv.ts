import { afterNextRender, Component, computed, DestroyRef, ElementRef, inject, Injector, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { Subscription, switchMap, takeWhile, timer } from 'rxjs';

import {
  ATTENTE_MAX_CV_MS,
  formatsCvAcceptes,
  INTERVALLE_SUIVI_CV_MS,
  messageEnvoiCv,
  tailleLisible,
  verifierFichiersCv
} from '../../../core/services/import-cv/fichiers-cv';
import { ImportCvService } from '../../../core/services/import-cv/import-cv-service';
import { DifferencesCv, DisponibiliteImportCv, ImportCv } from '../../../core/services/models/import-cv.model';
import { BoutonRetour } from '../../../shared/bouton-retour/bouton-retour';
import { ApercuDifferences } from './apercu-differences/apercu-differences';

type Etat = 'chargement' | 'indisponible' | 'choix' | 'envoi' | 'analyse' | 'apercu' | 'enregistrement' | 'termine' | 'echec';

/**
 * Mettre à jour son profil avec un nouveau CV : dépôt, analyse (comme dans « Compléter mon profil »), puis
 * aperçu des différences avec le profil actuel. Seul ce que le membre accepte est écrit ; le fichier n'est pas gardé.
 */
@Component({
  selector: 'app-mise-a-jour-cv',
  imports: [RouterLink, BoutonRetour, ApercuDifferences],
  templateUrl: './mise-a-jour-cv.html',
  styleUrl: './mise-a-jour-cv.scss'
})
export class MiseAJourCv {
  private readonly importCv = inject(ImportCvService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);

  protected readonly etat = signal<Etat>('chargement');
  protected readonly disponibilite = signal<DisponibiliteImportCv | null>(null);
  protected readonly fichiers = signal<File[]>([]);
  protected readonly consentement = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly differences = signal<DifferencesCv | null>(null);
  protected readonly nombreAppliques = signal(0);

  protected readonly formatsAcceptes = computed(() => formatsCvAcceptes(this.disponibilite()));
  protected readonly peutEnvoyer = computed(() => this.fichiers().length > 0 && this.consentement() && this.etat() === 'choix');
  protected readonly aucuneDifference = computed(() => {
    const d = this.differences();
    return !!d && d.identite.length + d.formations.length + d.experiences.length + d.competences.length + d.langues.length === 0;
  });

  private importId: string | null = null;
  private suivi: Subscription | null = null;

  constructor() {
    this.importCv.disponibilite().subscribe({
      next: (disponibilite) => {
        this.disponibilite.set(disponibilite);
        this.etat.set(disponibilite.disponible ? 'choix' : 'indisponible');
      },
      error: () => {
        this.etat.set('echec');
        this.erreur.set('Impossible de préparer l’import de CV. Réessayez plus tard.');
      }
    });
  }

  protected tailleLisible(fichier: File): string {
    return tailleLisible(fichier.size);
  }

  protected choisir(evenement: Event): void {
    const champ = evenement.target as HTMLInputElement;
    const ajoutes = Array.from(champ.files ?? []);
    // Champ vidé après chaque choix : on peut ajouter des captures en plusieurs fois
    champ.value = '';
    const probleme = verifierFichiersCv([...this.fichiers(), ...ajoutes], this.disponibilite());
    this.erreur.set(probleme);
    if (!probleme) this.fichiers.update((liste) => [...liste, ...ajoutes]);
  }

  protected retirer(index: number): void {
    this.fichiers.update((liste) => liste.filter((_, i) => i !== index));
    this.erreur.set(null);
  }

  protected majConsentement(evenement: Event): void {
    this.consentement.set((evenement.target as HTMLInputElement).checked);
  }

  protected envoyer(): void {
    const probleme = verifierFichiersCv(this.fichiers(), this.disponibilite());
    if (probleme || !this.consentement()) {
      this.erreur.set(probleme ?? 'Cochez la case d’accord pour continuer.');
      return;
    }
    this.erreur.set(null);
    this.etat.set('envoi');
    this.importCv.deposer(this.fichiers(), true).subscribe({
      next: (importCv) => {
        this.importId = importCv.id;
        this.etat.set('analyse');
        this.suivre(importCv.id);
      },
      error: (err: { status?: number; error?: { message?: string } }) => {
        this.etat.set('choix');
        this.erreur.set(messageEnvoiCv(err));
      }
    });
  }

  /** Annuler l'analyse ou l'aperçu : l'import est abandonné, rien n'est écrit. */
  protected annuler(): void {
    this.suivi?.unsubscribe();
    if (this.importId) this.importCv.abandonner(this.importId).subscribe({ error: () => undefined });
    this.recommencer();
  }

  protected recommencer(): void {
    this.importId = null;
    this.differences.set(null);
    this.fichiers.set([]);
    this.erreur.set(null);
    this.etat.set('choix');
    this.placerFocus('h1');
  }

  protected appliquer(cles: string[]): void {
    if (!this.importId) return;
    this.etat.set('enregistrement');
    this.erreur.set(null);
    this.importCv.appliquerSelection(this.importId, cles).subscribe({
      next: () => {
        this.importId = null;
        this.nombreAppliques.set(cles.length);
        this.etat.set('termine');
        this.placerFocus('#titre-termine');
      },
      error: (err: { status?: number; error?: { message?: string } }) => {
        if (err?.status === 409) {
          // Brouillon expiré ou déjà utilisé : il faut redéposer le CV
          this.importId = null;
          this.etat.set('echec');
          this.erreur.set(err.error?.message ?? 'Cette analyse n’est plus disponible. Déposez à nouveau votre CV.');
          return;
        }
        this.etat.set('apercu');
        this.erreur.set(err?.error?.message ?? 'Votre profil n’a pas pu être mis à jour. Réessayez.');
      }
    });
  }

  private suivre(id: string): void {
    const debut = Date.now();
    this.suivi?.unsubscribe();
    this.suivi = timer(INTERVALLE_SUIVI_CV_MS, INTERVALLE_SUIVI_CV_MS)
      .pipe(
        switchMap(() => this.importCv.consulter(id)),
        takeWhile((importCv) => importCv.statut === 'EN_COURS' && Date.now() - debut < ATTENTE_MAX_CV_MS, true),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe({
        next: (importCv) => this.traiter(importCv, Date.now() - debut >= ATTENTE_MAX_CV_MS),
        error: () => this.echouer('Le suivi de l’analyse a été interrompu. Réessayez.')
      });
  }

  private traiter(importCv: ImportCv, delaiDepasse: boolean): void {
    if (importCv.statut === 'PRET') {
      this.importCv.differences(importCv.id).subscribe({
        next: (differences) => {
          this.differences.set(differences);
          this.etat.set('apercu');
          this.placerFocus('#titre-apercu');
        },
        error: () => this.echouer('Impossible de comparer votre CV à votre profil. Réessayez.')
      });
    } else if (importCv.statut === 'ECHEC' || importCv.statut === 'ABANDONNE') {
      this.echouer(importCv.message ?? 'L’analyse de votre CV n’a pas abouti.');
    } else if (delaiDepasse) {
      this.echouer('L’analyse prend trop de temps. Réessayez dans quelques minutes.');
    }
  }

  private echouer(message: string): void {
    this.etat.set('echec');
    this.erreur.set(message);
  }

  /** Le contenu change d'étape : le focus suit, pour qu'un lecteur d'écran l'annonce. */
  private placerFocus(selecteur: string): void {
    afterNextRender(() => {
      const cible = this.hote.nativeElement.querySelector<HTMLElement>(selecteur);
      if (!cible) return;
      cible.tabIndex = -1;
      cible.focus();
    }, { injector: this.injector });
  }
}
