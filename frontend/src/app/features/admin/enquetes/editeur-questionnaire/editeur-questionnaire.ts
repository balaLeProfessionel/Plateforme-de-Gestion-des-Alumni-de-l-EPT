import { HttpErrorResponse } from '@angular/common/http';
import { afterNextRender, Component, computed, DestroyRef, ElementRef, inject, Injector, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { applyEach, disabled, form, FormField, maxLength, required, submit, validate } from '@angular/forms/signals';
import { ActivatedRoute, Router } from '@angular/router';
import { firstValueFrom, Observable } from 'rxjs';
import { QuestionnairesService } from '../../../../core/services/enquetes/questionnaires';
import { LIMITES_QUESTIONNAIRE, Questionnaire, aDesOptions } from '../../../../core/services/models/enquete.model';
import { focaliserPremiereErreur } from '../../../../shared/formulaires/focus-premiere-erreur';
import { PageAdmin } from '../../page-admin/page-admin';
import { EditionQuestion } from './edition-question/edition-question';
import {
  SaisieQuestionnaire, deplacer, nouvelleQuestion, nouvelleSection, questionnaireVierge, requeteDepuis, saisieDepuis,
} from './saisie-questionnaire';

const ECHEC = Symbol('echec');

/**
 * Éditeur d’un questionnaire (#52) : sections (une page chacune) et questions, réordonnées par boutons.
 * Verrouillé (utilisé par une campagne), il ne corrige plus que les textes ; le modèle fourni d’office se lit seulement.
 */
@Component({
  selector: 'app-editeur-questionnaire',
  imports: [FormField, PageAdmin, EditionQuestion],
  templateUrl: './editeur-questionnaire.html',
  styleUrls: ['../../formulaire-admin.scss', '../../etats-admin.scss', './editeur-questionnaire.scss'],
})
export class EditeurQuestionnaire {
  private readonly service = inject(QuestionnairesService);
  private readonly router = inject(Router);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);

  protected readonly parents = [{ libelle: 'Questionnaires', lien: '/admin/enquetes/questionnaires' }];
  protected readonly limites = LIMITES_QUESTIONNAIRE;
  protected readonly identifiant = signal<string | null>(null);
  protected readonly questionnaire = signal<Questionnaire | null>(null);
  protected readonly chargement = signal(false);
  protected readonly erreurChargement = signal<string | null>(null);
  protected readonly messageErreur = signal<string | null>(null);
  protected readonly confirmation = signal<string | null>(null);
  protected readonly enCours = signal(false);
  private readonly zoneConfirmation = viewChild<ElementRef<HTMLElement>>('zoneConfirmation');

  protected readonly verrouille = computed(() => this.questionnaire()?.verrouille ?? false);
  protected readonly lectureSeule = computed(() => this.questionnaire()?.modele ?? false);
  /** Ajouter, retirer ou réordonner : interdit sur un questionnaire verrouillé ou un modèle. */
  protected readonly structureFigee = computed(() => this.verrouille() || this.lectureSeule());
  protected readonly titrePage = computed(() => this.identifiant() ? this.questionnaire()?.titre ?? 'Questionnaire' : 'Nouveau questionnaire');

  protected readonly modele = signal<SaisieQuestionnaire>(questionnaireVierge());
  protected readonly nombreQuestions = computed(() =>
    this.modele().sections.reduce((total, section) => total + section.questions.length, 0));
  protected readonly formulaire = form(this.modele, (chemin) => {
    required(chemin.titre, { message: 'Donnez un titre au questionnaire.' });
    maxLength(chemin.titre, 160, { message: '160 caractères au maximum.' });
    maxLength(chemin.description, 1000, { message: '1 000 caractères au maximum.' });
    applyEach(chemin.sections, (section) => {
      required(section.titre, { message: 'Donnez un titre à cette section.' });
      maxLength(section.titre, 160, { message: '160 caractères au maximum.' });
      maxLength(section.description, 500, { message: '500 caractères au maximum.' });
      applyEach(section.questions, (question) => {
        required(question.libelle, { message: 'Écrivez la question.' });
        maxLength(question.libelle, 300, { message: '300 caractères au maximum.' });
        maxLength(question.aide, 500, { message: '500 caractères au maximum.' });
        disabled(question.type, () => this.verrouille());
        disabled(question.obligatoire, () => this.verrouille());
        // Les choix ne comptent que pour une question à choix : une question passée en « Nombre » garde ses
        // choix vides dans le modèle (ils ne sont pas envoyés) et ne doit pas bloquer l’enregistrement.
        validate(question.options, ({ value, valueOf }) => {
          if (!aDesOptions(valueOf(question.type))) return undefined;
          const libelles = value().map((option) => option.libelle.trim().toLowerCase());
          if (value().length < 2) return { kind: 'choix', message: 'Proposez au moins deux choix.' };
          if (libelles.some((libelle) => !libelle)) return { kind: 'vide', message: 'Écrivez chaque choix ou retirez-le.' };
          if (libelles.some((libelle) => libelle.length > 200)) return { kind: 'long', message: 'Un choix fait 200 caractères au maximum.' };
          return new Set(libelles).size < libelles.length
            ? { kind: 'doublon', message: 'Deux choix portent le même libellé.' } : undefined;
        });
      });
    });
  });

  constructor() {
    // Même composant d’un questionnaire à l’autre (après une duplication) : l’identifiant vient de l’URL.
    inject(ActivatedRoute).paramMap.pipe(takeUntilDestroyed(inject(DestroyRef))).subscribe((params) => {
      const id = params.get('id');
      this.identifiant.set(id);
      this.confirmation.set(null);
      this.messageErreur.set(null);
      if (id) void this.charger(id);
    });
  }

  protected ajouterSection(): void {
    this.modele.update((m) => m.sections.length >= this.limites.sections ? m
      : { ...m, sections: [...m.sections, nouvelleSection(m.sections.length + 1)] });
  }

  protected retirerSection(index: number): void {
    this.modele.update((m) => ({ ...m, sections: m.sections.filter((_, i) => i !== index) }));
  }

  protected deplacerSection(index: number, decalage: -1 | 1): void {
    this.modele.update((m) => ({ ...m, sections: deplacer(m.sections, index, decalage) }));
  }

  protected ajouterQuestion(section: number): void {
    if (this.nombreQuestions() >= this.limites.questions) return;
    this.modifierQuestions(section, (questions) =>
      questions.length >= this.limites.questionsParSection ? questions : [...questions, nouvelleQuestion()]);
  }

  protected retirerQuestion(section: number, index: number): void {
    this.modifierQuestions(section, (questions) => questions.filter((_, i) => i !== index));
  }

  protected deplacerQuestion(section: number, index: number, decalage: -1 | 1): void {
    this.modifierQuestions(section, (questions) => deplacer(questions, index, decalage));
  }

  protected async enregistrer(evenement: Event): Promise<void> {
    evenement.preventDefault();
    if (this.lectureSeule()) return;
    await submit(this.formulaire, {
      onInvalid: () => focaliserPremiereErreur(this.hote.nativeElement, this.injector),
      action: async () => {
        const id = this.identifiant();
        const requete = requeteDepuis(this.modele(), this.questionnaire()?.version ?? null);
        const enregistre = await this.executer(id ? this.service.modifier(id, requete) : this.service.creer(requete));
        if (enregistre === ECHEC) return undefined;
        if (!id) {
          await this.router.navigate(['/admin/enquetes/questionnaires', enregistre.id], { replaceUrl: true });
          return undefined;
        }
        this.appliquer(enregistre);
        this.annoncer('Questionnaire enregistré.');
        return undefined;
      },
    });
  }

  protected async dupliquer(): Promise<void> {
    const id = this.identifiant();
    if (!id) return;
    const copie = await this.executer(this.service.dupliquer(id));
    if (copie !== ECHEC) await this.router.navigate(['/admin/enquetes/questionnaires', copie.id]);
  }

  private modifierQuestions(section: number, transformer: (q: SaisieQuestionnaire['sections'][number]['questions'])
    => SaisieQuestionnaire['sections'][number]['questions']): void {
    this.modele.update((m) => ({
      ...m,
      sections: m.sections.map((s, i) => i === section ? { ...s, questions: transformer(s.questions) } : s),
    }));
  }

  private async charger(id: string): Promise<void> {
    this.chargement.set(true);
    this.erreurChargement.set(null);
    try {
      this.appliquer(await firstValueFrom(this.service.obtenir(id)));
    } catch (erreur) {
      this.erreurChargement.set(erreur instanceof HttpErrorResponse && erreur.status === 404
        ? 'Ce questionnaire est introuvable.' : 'Impossible de charger le questionnaire.');
    } finally {
      this.chargement.set(false);
    }
  }

  private appliquer(questionnaire: Questionnaire): void {
    this.questionnaire.set(questionnaire);
    this.modele.set(saisieDepuis(questionnaire));
    this.formulaire().reset();
  }

  private async executer<T>(requete: Observable<T>): Promise<T | typeof ECHEC> {
    this.enCours.set(true);
    this.messageErreur.set(null);
    this.confirmation.set(null);
    try {
      return await firstValueFrom(requete);
    } catch (erreur) {
      this.messageErreur.set(erreur instanceof HttpErrorResponse && erreur.error?.message
        ? erreur.error.message : 'L’opération a échoué. Réessayez.');
      return ECHEC;
    } finally {
      this.enCours.set(false);
    }
  }

  private annoncer(message: string): void {
    this.confirmation.set(message);
    afterNextRender(() => this.zoneConfirmation()?.nativeElement.focus(), { injector: this.injector });
  }
}
