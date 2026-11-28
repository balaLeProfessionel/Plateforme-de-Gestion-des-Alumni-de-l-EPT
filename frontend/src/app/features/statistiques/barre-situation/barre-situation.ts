import { Component, computed, input } from '@angular/core';
import { CATEGORIES_SITUATION, LIBELLES_CATEGORIE, SyntheseInsertion } from '../../../core/services/models/statistiques.model';
import { effectif } from '../format';
import { COULEURS_SITUATION } from '../options-graphiques';

/** La situation de tous les diplômés retenus, en une barre segmentée ; la légende donne les effectifs. */
@Component({
  selector: 'app-barre-situation',
  template: `
    <div class="barre" aria-hidden="true">
      @for (segment of segments(); track segment.cle) {
        @if (segment.part > 0) {
          <span [style.flex-grow]="segment.part" [style.background]="segment.couleur" [title]="segment.libelle"></span>
        }
      }
    </div>
    <ul class="legende">
      @for (segment of segments(); track segment.cle) {
        <li>
          <span class="pastille" [style.background]="segment.couleur" aria-hidden="true"></span>
          <span class="libelle">{{ segment.libelle }}</span>
          <strong>{{ segment.effectif }}</strong>
        </li>
      }
    </ul>
  `,
  styles: `
    :host { display: block; }
    .barre { display: flex; gap: 2px; height: 1.25rem; overflow: hidden; border-radius: 6px; background: var(--ept-squelette); }
    .barre span { min-width: 4px; }
    .legende { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 11rem), 1fr)); gap: 0.5rem 1rem;
      margin: 0.9rem 0 0; padding: 0; list-style: none; font-size: 0.875rem; }
    li { display: flex; align-items: center; gap: 0.5rem; min-width: 0; }
    .pastille { flex: none; width: 0.75rem; height: 0.75rem; border-radius: 3px; }
    .libelle { min-width: 0; color: var(--ept-text-secondary); }
    strong { margin-left: auto; color: var(--ept-text); font-variant-numeric: tabular-nums; }
  `,
})
export class BarreSituation {
  readonly synthese = input.required<SyntheseInsertion>();

  protected readonly segments = computed(() => CATEGORIES_SITUATION.map((cle) => {
    const nombre = this.synthese()[cle];
    return {
      cle, libelle: LIBELLES_CATEGORIE[cle], couleur: COULEURS_SITUATION[cle],
      part: nombre ?? 0, effectif: effectif(nombre),
    };
  }));
}
