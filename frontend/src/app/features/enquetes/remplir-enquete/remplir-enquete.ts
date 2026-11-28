import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { afterNextRender, Component, computed, DestroyRef, effect, ElementRef, inject, Injector, signal } from '@angular/core';
import { applyEach, form, validate } from '@angular/forms/signals';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { EnquetesService } from '../../../core/services/enquetes/enquetes';
import { Enquete } from '../../../core/services/models/enquete.model';
import { BoutonRetour } from '../../../shared/bouton-retour/bouton-retour';
import { QuestionEnqueteComponent } from './question-enquete/question-enquete';
import { SaisieReponse, erreurDe, estVide, questionsDe, saisiesDepuis, valeursDepuis } from './saisie-enquete';

/** Délai entre la dernière frappe et l’enregistrement automatique du brouillon. */
export const DELAI_BROUILLON = 1500;

type EtatSauvegarde = 'aucun' | 'en-cours' | 'enregistre' | 'echec';

/**
 * Réponse à une enquête (#53) : une section par page, brouillon enregistré sur le serveur au fil de la saisie,
 * puis envoi définitif. Les questions obligatoires sont vérifiées avant de changer de section et avant l’envoi.
 */
@Component({
  selector: 'app-remplir-enquete',
  imports: [DatePipe, RouterLink, BoutonRetour, QuestionEnqueteComponent],
  templateUrl: './remplir-enquete.html',
  styleUrl: './remplir-enquete.scss',
})
export class RemplirEnquete {
  private readonly service = inject(EnquetesService);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);
  private readonly id = inject(ActivatedRoute).snapshot.paramMap.get('id') ?? '';

  protected readonly enquete = signal<Enquete | null>(null);
  protected readonly erreurChargement = signal<string | null>(null);
  protected readonly section = signal(0);
  /** Dernière section ouverte : les étapes jusqu’à elle se rouvrent d’un clic. */
  protected readonly atteinte = signal(0);
  protected readonly etatSauvegarde = signal<EtatSauvegarde>('aucun');
  protected readonly enregistreLe = signal<Date | null>(null);
  protected readonly envoiEnCours = signal(false);
  protected readonly erreurEnvoi = signal<string | null>(null);

  protected readonly questions = computed(() => questionsDe(this.enquete()?.sections ?? []));
  private readonly parId = computed(() => new Map(this.questions().map((q) => [q.id, q])));
  /** Index de la première question de chaque section dans la liste des réponses. */
  protected readonly debuts = computed(() => {
    let total = 0;
    return (this.enquete()?.sections ?? []).map((s) => { const debut = total; total += s.questions.length; return debut; });
  });
  protected readonly soumise = computed(() => this.enquete()?.statutReponse === 'SOUMISE');
  protected readonly fermee = computed(() => !!this.enquete() && this.enquete()!.statutCampagne !== 'OUVERTE');
  protected readonly derniere = computed(() => this.section() >= (this.enquete()?.sections.length ?? 1) - 1);

  protected readonly modele = signal<{ reponses: SaisieReponse[] }>({ reponses: [] });
  protected readonly nombreRepondues = computed(() => this.modele().reponses
    .filter((saisie, i) => this.questions()[i] && !estVide(saisie, this.questions()[i])).length);
  protected readonly avancement = computed(() =>
    this.questions().length ? Math.round((this.nombreRepondues() * 100) / this.questions().length) : 0);
  /** Durée estimée : environ vingt secondes par question, une minute au moins. */
  protected readonly duree = computed(() => Math.max(1, Math.round(this.questions().length / 3)));
  protected readonly formulaire = form(this.modele, (chemin) => {
    applyEach(chemin.reponses, (reponse) => {
      validate(reponse, ({ value }) => {
        const question = this.parId().get(value().questionId);
        const message = question ? erreurDe(value(), question) : null;
        return message ? { kind: 'reponse', message } : undefined;
      });
    });
  });

  /** Dernier contenu envoyé au serveur, pour n’enregistrer que ce qui a changé. */
  private dernierEnvoi = '';
  private minuteur: ReturnType<typeof setTimeout> | undefined;

  constructor() {
    void this.charger();
    effect(() => {
      const reponses = this.modele().reponses;
      if (!this.enquete() || this.soumise() || this.fermee()) return;
      const contenu = JSON.stringify(valeursDepuis(reponses, this.questions()));
      if (contenu === this.dernierEnvoi) return;
      clearTimeout(this.minuteur);
      this.minuteur = setTimeout(() => void this.enregistrerBrouillon(), DELAI_BROUILLON);
    });
    inject(DestroyRef).onDestroy(() => clearTimeout(this.minuteur));
  }

  /** Retour à une section déjà ouverte ; vers l’avant, les questions obligatoires sont d’abord vérifiées. */
  protected allerVers(cible: number): void {
    if (cible < this.section()) this.allerA(cible);
    else if (cible <= this.atteinte() && this.verifier(this.indexDeSection(this.section()))) this.allerA(cible);
  }

  protected precedente(): void {
    this.allerA(this.section() - 1);
  }

  protected suivante(): void {
    if (this.verifier(this.indexDeSection(this.section()))) this.allerA(this.section() + 1);
  }

  protected async envoyer(): Promise<void> {
    const tous = this.questions().map((_, i) => i);
    if (!this.verifier(tous)) return;
    clearTimeout(this.minuteur);
    this.envoiEnCours.set(true);
    this.erreurEnvoi.set(null);
    try {
      const enquete = await firstValueFrom(this.service.soumettre(this.id, valeursDepuis(this.modele().reponses, this.questions())));
      this.enquete.set(enquete);
      afterNextRender(() => this.hote.nativeElement.querySelector<HTMLElement>('#merci')?.focus(), { injector: this.injector });
    } catch (erreur) {
      this.erreurEnvoi.set(erreur instanceof HttpErrorResponse && erreur.error?.message
        ? erreur.error.message : 'L’envoi a échoué. Vos réponses sont gardées : réessayez.');
    } finally {
      this.envoiEnCours.set(false);
    }
  }

  private async charger(): Promise<void> {
    try {
      const enquete = await firstValueFrom(this.service.obtenir(this.id));
      const saisies = saisiesDepuis(questionsDe(enquete.sections), enquete.reponses);
      this.dernierEnvoi = JSON.stringify(valeursDepuis(saisies, questionsDe(enquete.sections)));
      this.modele.set({ reponses: saisies });
      this.enquete.set(enquete);
    } catch (erreur) {
      this.erreurChargement.set(erreur instanceof HttpErrorResponse && erreur.status === 404
        ? 'Cette enquête est introuvable, ou vous n’y êtes pas invité.' : 'Impossible de charger l’enquête.');
    }
  }

  private async enregistrerBrouillon(): Promise<void> {
    const valeurs = valeursDepuis(this.modele().reponses, this.questions());
    const contenu = JSON.stringify(valeurs);
    this.etatSauvegarde.set('en-cours');
    try {
      await firstValueFrom(this.service.enregistrerBrouillon(this.id, valeurs));
      this.dernierEnvoi = contenu;
      this.enregistreLe.set(new Date());
      this.etatSauvegarde.set('enregistre');
    } catch {
      this.etatSauvegarde.set('echec');
    }
  }

  private indexDeSection(section: number): number[] {
    const debut = this.debuts()[section] ?? 0;
    const nombre = this.enquete()?.sections[section]?.questions.length ?? 0;
    return Array.from({ length: nombre }, (_, i) => debut + i);
  }

  /** Marque les réponses comme vues ; à la première erreur, ouvre sa section et y place le focus. */
  private verifier(indices: number[]): boolean {
    indices.forEach((i) => this.formulaire.reponses[i]().markAsTouched());
    const premiere = indices.find((i) => this.formulaire.reponses[i]().invalid());
    if (premiere === undefined) return true;
    this.section.set(this.debuts().filter((debut) => debut <= premiere).length - 1);
    const cle = `q-${this.questions()[premiere].id}`;
    afterNextRender(() => {
      const zone = this.hote.nativeElement.querySelector<HTMLElement>(`#${CSS.escape(cle)}`)
        ?? this.hote.nativeElement.querySelector<HTMLElement>(`[name="${cle}"], #${CSS.escape(cle)}-erreur`);
      const cible = zone?.closest('fieldset')?.querySelector<HTMLElement>('input') ?? zone;
      cible?.focus();
    }, { injector: this.injector });
    return false;
  }

  private allerA(section: number): void {
    this.section.set(section);
    this.atteinte.update((max) => Math.max(max, section));
    afterNextRender(() => {
      const titre = this.hote.nativeElement.querySelector<HTMLElement>('#titre-section');
      titre?.focus();
      titre?.scrollIntoView?.({ block: 'start' });
    }, { injector: this.injector });
  }
}
