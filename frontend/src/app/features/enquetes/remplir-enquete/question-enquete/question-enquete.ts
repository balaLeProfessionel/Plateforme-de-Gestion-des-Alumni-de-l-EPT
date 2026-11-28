import { Component, computed, input } from '@angular/core';
import { FieldTree, FormField } from '@angular/forms/signals';
import { QuestionEnquete } from '../../../../core/services/models/enquete.model';
import { LONGUEURS, SaisieReponse } from '../saisie-enquete';

/**
 * Une question de l’enquête et son champ de réponse. Textes, nombre et date passent par [formField] ; choix et
 * échelle par des boutons radio et des cases qui modifient la valeur du champ.
 */
@Component({
  selector: 'app-question-enquete',
  imports: [FormField],
  templateUrl: './question-enquete.html',
  styleUrl: './question-enquete.scss',
  host: { '[class.en-erreur]': '!!erreur()' },
})
export class QuestionEnqueteComponent {
  readonly champ = input.required<FieldTree<SaisieReponse>>();
  readonly question = input.required<QuestionEnquete>();
  readonly numero = input.required<number>();
  readonly lectureSeule = input(false);

  protected readonly longueurs = LONGUEURS;
  protected readonly notes = ['1', '2', '3', '4', '5'];
  protected readonly cle = computed(() => `q-${this.question().id}`);
  protected readonly decrit = computed(() => (this.question().aide ? `${this.cle()}-aide ` : '') + `${this.cle()}-erreur`);
  protected readonly erreur = computed(() => {
    const etat = this.champ()();
    return etat.touched() ? etat.errors()[0]?.message ?? null : null;
  });

  /** Touche affichée devant un choix : A, B, C… */
  protected lettre(index: number): string {
    return String.fromCharCode(65 + index);
  }

  protected choisirUnique(optionId: string): void {
    this.modifier((s) => ({ ...s, optionIds: [optionId] }));
  }

  protected basculerOption(optionId: string): void {
    this.modifier((s) => ({
      ...s,
      optionIds: s.optionIds.includes(optionId) ? s.optionIds.filter((id) => id !== optionId) : [...s.optionIds, optionId],
    }));
  }

  protected noter(note: string): void {
    this.modifier((s) => ({ ...s, nombre: note }));
  }

  private modifier(transformer: (saisie: SaisieReponse) => SaisieReponse): void {
    if (this.lectureSeule()) return;
    this.champ()().value.update(transformer);
    this.champ()().markAsTouched();
  }
}
