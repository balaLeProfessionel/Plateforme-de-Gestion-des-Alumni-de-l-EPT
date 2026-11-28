import { formatDate } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, ElementRef, inject, Injector, LOCALE_ID, signal } from '@angular/core';
import { disabled, form, FormField, maxLength, required, submit, validate } from '@angular/forms/signals';
import { ActivatedRoute, Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { CampagnesService } from '../../../../core/services/enquetes/campagnes';
import { QuestionnairesService } from '../../../../core/services/enquetes/questionnaires';
import { FilieresService } from '../../../../core/services/filieres/filieres';
import { CLASSES_PAR_CYCLE, Classe, LIBELLES_CLASSE } from '../../../../core/services/models/classe.model';
import { Campagne, ROLES_CIBLABLES, ResumeQuestionnaire, RoleCiblable } from '../../../../core/services/models/enquete.model';
import { focaliserPremiereErreur } from '../../../../shared/formulaires/focus-premiere-erreur';
import { PageAdmin } from '../../page-admin/page-admin';
import {
  SaisieCampagne, basculer, campagneVierge, ciblageDepuis, lirePromotions, requeteDepuis, saisieDepuis,
} from './saisie-campagne';

/**
 * Création ou modification d’une campagne (#51). Selon le statut, certains champs se figent comme sur le serveur :
 * questionnaire et anonymat après la programmation, population et ouverture après l’ouverture.
 */
@Component({
  selector: 'app-formulaire-campagne',
  imports: [FormField, PageAdmin],
  templateUrl: './formulaire-campagne.html',
  styleUrls: ['../../formulaire-admin.scss', '../../etats-admin.scss', './formulaire-campagne.scss'],
})
export class FormulaireCampagne {
  private readonly service = inject(CampagnesService);
  private readonly router = inject(Router);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);
  private readonly locale = inject(LOCALE_ID);

  protected readonly parents = [{ libelle: 'Campagnes', lien: '/admin/enquetes/campagnes' }];
  protected readonly rolesCiblables = ROLES_CIBLABLES;
  protected readonly iconesPublic: Record<RoleCiblable, string> = { ALUMNI: 'pi-graduation-cap', ETUDIANT: 'pi-book', PERSONNEL: 'pi-briefcase' };
  protected readonly cycles = CLASSES_PAR_CYCLE;
  protected readonly libellesClasse = LIBELLES_CLASSE;
  protected readonly filieres = inject(FilieresService).proposees();
  protected readonly questionnaires = signal<ResumeQuestionnaire[]>([]);

  protected readonly identifiant = signal<string | null>(inject(ActivatedRoute).snapshot.paramMap.get('id'));
  protected readonly campagne = signal<Campagne | null>(null);
  protected readonly erreurChargement = signal<string | null>(null);
  protected readonly messageErreur = signal<string | null>(null);
  /** Nombre de membres ciblés ; « calcul » pendant la requête, null si elle échoue. */
  protected readonly population = signal<number | null | 'calcul'>('calcul');

  private readonly statut = computed(() => this.campagne()?.statut ?? 'BROUILLON');
  protected readonly questionnaireFige = computed(() => this.statut() !== 'BROUILLON');
  protected readonly ciblageFige = computed(() => !['BROUILLON', 'PROGRAMMEE'].includes(this.statut()));
  protected readonly clotureFigee = computed(() => ['CLOTUREE', 'ARCHIVEE'].includes(this.statut()));
  protected readonly titrePage = computed(() => this.identifiant() ? 'Modifier la campagne' : 'Nouvelle campagne');

  protected readonly modele = signal<SaisieCampagne>(campagneVierge());
  protected readonly formulaire = form(this.modele, (chemin) => {
    required(chemin.titre, { message: 'Donnez un titre à la campagne.' });
    maxLength(chemin.titre, 160, { message: '160 caractères au maximum.' });
    maxLength(chemin.description, 1000, { message: '1 000 caractères au maximum.' });
    required(chemin.questionnaireId, { message: 'Choisissez un questionnaire.' });
    required(chemin.ouverture, { message: 'Indiquez la date d’ouverture.' });
    required(chemin.cloture, { message: 'Indiquez la date de clôture.' });
    disabled(chemin.questionnaireId, () => this.questionnaireFige());
    disabled(chemin.anonyme, () => this.questionnaireFige());
    disabled(chemin.ouverture, () => this.ciblageFige());
    disabled(chemin.promotions, () => this.ciblageFige());
    disabled(chemin.cloture, () => this.clotureFigee());
    validate(chemin.cloture, ({ value, valueOf }) => {
      const ouverture = valueOf(chemin.ouverture);
      return value() && ouverture && value() <= ouverture
        ? { kind: 'chronologie', message: 'La clôture doit suivre l’ouverture.' } : undefined;
    });
    validate(chemin.roles, ({ value }) => value().length === 0
      ? { kind: 'roles', message: 'Choisissez au moins un public.' } : undefined);
    validate(chemin.promotions, ({ value }) => lirePromotions(value()) === null
      ? { kind: 'promotions', message: 'Écrivez des années à quatre chiffres, séparées par des virgules.' } : undefined);
  });

  /** Questionnaire de la campagne absent de la première page de la bibliothèque : proposé quand même. */
  protected readonly questionnaireHorsListe = computed(() => {
    const lie = this.campagne()?.questionnaire;
    return lie && !this.questionnaires().some((q) => q.id === lie.id) ? lie : null;
  });
  /** Récapitulatif : questionnaire choisi, durée et dates des rappels automatiques (J-7 et J-2). */
  protected readonly questionnaireChoisi = computed(() => {
    const id = this.modele().questionnaireId;
    return this.questionnaires().find((q) => q.id === id) ?? this.campagne()?.questionnaire ?? null;
  });
  protected readonly dureeJours = computed(() => {
    const { ouverture, cloture } = this.modele();
    const ecart = Date.parse(cloture) - Date.parse(ouverture);
    return ecart > 0 ? Math.max(1, Math.round(ecart / 86_400_000)) : null;
  });
  protected readonly rappels = computed(() => {
    const { ouverture, cloture } = this.modele();
    const debut = Date.parse(ouverture);
    const fin = Date.parse(cloture);
    if (!(fin > debut)) return [];
    return [7, 2].map((jours) => fin - jours * 86_400_000).filter((moment) => moment > debut)
      .map((moment) => formatDate(moment, 'd MMM', this.locale));
  });
  protected readonly cibleAlumni = computed(() => this.modele().roles.includes('ALUMNI'));
  protected readonly cibleEtudiants = computed(() => this.modele().roles.includes('ETUDIANT'));
  private readonly ciblage = computed(() => ciblageDepuis(this.modele()), {
    equal: (a, b) => JSON.stringify(a) === JSON.stringify(b),
  });

  constructor() {
    inject(QuestionnairesService).lister(0, 48).subscribe({
      next: (page) => this.questionnaires.set(page.contenu),
    });
    const id = this.identifiant();
    if (id) {
      this.service.obtenir(id).subscribe({
        next: (campagne) => {
          this.campagne.set(campagne);
          this.modele.set(saisieDepuis(campagne));
        },
        error: (erreur: HttpErrorResponse) => this.erreurChargement.set(erreur.status === 404
          ? 'Cette campagne est introuvable.' : 'Impossible de charger la campagne.'),
      });
    }
    // Nombre de membres ciblés, recalculé 400 ms après la dernière modification de la population.
    effect((nettoyer) => {
      const ciblage = this.ciblage();
      if (ciblage.roles.length === 0) {
        this.population.set(0);
        return;
      }
      this.population.set('calcul');
      const minuteur = setTimeout(() => this.service.compterPopulation(ciblage).subscribe({
        next: (resultat) => this.population.set(resultat.nombre),
        error: () => this.population.set(null),
      }), 400);
      nettoyer(() => clearTimeout(minuteur));
    });
  }

  protected basculerRole(role: RoleCiblable): void {
    this.modele.update((m) => ({ ...m, roles: basculer(m.roles, role) }));
    this.formulaire.roles().markAsTouched();
  }

  protected basculerFiliere(id: string): void {
    this.modele.update((m) => ({ ...m, filiereIds: basculer(m.filiereIds, id) }));
  }

  protected basculerClasse(classe: Classe): void {
    this.modele.update((m) => ({ ...m, classes: basculer(m.classes, classe) }));
  }

  protected async enregistrer(evenement: Event): Promise<void> {
    evenement.preventDefault();
    await submit(this.formulaire, {
      onInvalid: () => focaliserPremiereErreur(this.hote.nativeElement, this.injector),
      action: async () => {
        this.messageErreur.set(null);
        const id = this.identifiant();
        const requete = requeteDepuis(this.modele(), this.campagne()?.version ?? null);
        try {
          const enregistree = await firstValueFrom(id ? this.service.modifier(id, requete) : this.service.creer(requete));
          await this.router.navigate(['/admin/enquetes/campagnes', enregistree.id], { replaceUrl: !id });
        } catch (erreur) {
          this.messageErreur.set(erreur instanceof HttpErrorResponse && erreur.error?.message
            ? erreur.error.message : 'L’enregistrement a échoué. Réessayez.');
        }
        return undefined;
      },
    });
  }
}
