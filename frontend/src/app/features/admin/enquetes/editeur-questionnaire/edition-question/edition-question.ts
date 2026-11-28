import { Component, computed, input, output } from '@angular/core';
import { FieldTree, FormField } from '@angular/forms/signals';
import {
  LIBELLES_TYPE_QUESTION, LIMITES_QUESTIONNAIRE, TYPES_QUESTION, aDesOptions,
} from '../../../../../core/services/models/enquete.model';
import { SaisieQuestion, deplacer } from '../saisie-questionnaire';

/** Une question de l’éditeur : libellé, type, caractère obligatoire et, pour un choix, la liste des choix. */
@Component({
  selector: 'app-edition-question',
  imports: [FormField],
  templateUrl: './edition-question.html',
  styleUrl: './edition-question.scss',
})
export class EditionQuestion {
  readonly champ = input.required<FieldTree<SaisieQuestion>>();
  /** Préfixe unique des identifiants HTML (ex. « q-0-2 »). */
  readonly cle = input.required<string>();
  readonly numero = input.required<number>();
  /** Questionnaire utilisé par une campagne : seuls les textes se corrigent. */
  readonly verrouille = input(false);
  readonly premiere = input(false);
  readonly derniere = input(false);
  readonly deplacee = output<-1 | 1>();
  readonly retiree = output<void>();

  protected readonly types = TYPES_QUESTION;
  protected readonly libellesType = LIBELLES_TYPE_QUESTION;
  protected readonly maxOptions = LIMITES_QUESTIONNAIRE.options;
  protected readonly valeur = computed(() => this.champ()().value());
  protected readonly avecOptions = computed(() => aDesOptions(this.valeur().type));

  protected ajouterOption(): void {
    this.modifierOptions((options) => options.length >= this.maxOptions ? options : [...options, { id: null, libelle: '' }]);
  }

  protected retirerOption(index: number): void {
    this.modifierOptions((options) => options.filter((_, i) => i !== index));
  }

  protected deplacerOption(index: number, decalage: -1 | 1): void {
    this.modifierOptions((options) => deplacer(options, index, decalage));
  }

  protected enErreur(champ: FieldTree<unknown>): boolean {
    return champ().touched() && champ().invalid();
  }

  private modifierOptions(transformer: (options: SaisieQuestion['options']) => SaisieQuestion['options']): void {
    this.champ()().value.update((question) => ({ ...question, options: transformer(question.options) }));
  }
}
