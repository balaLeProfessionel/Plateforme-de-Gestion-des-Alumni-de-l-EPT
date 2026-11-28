import { Component, computed, input } from '@angular/core';
import { StatistiquesInsertion } from '../../../core/services/models/statistiques.model';
import { effectif, mois, pourcentage } from '../format';

interface Indicateur { libelle: string; valeur: string; detail: string; reference: string | null }

function partAilleurs(s: StatistiquesInsertion): number | null {
  const { senegal, afrique, horsAfrique } = s.zones;
  if (senegal === null || afrique === null || horsAfrique === null) return null;
  const total = senegal + afrique + horsAfrique;
  return total > 0 ? (afrique + horsAfrique) / total : null;
}

/** Les chiffres clés d’un périmètre ; avec une référence (l’école), chacun rappelle la valeur de l’école. */
@Component({
  selector: 'app-indicateurs',
  template: `
    <ul aria-label="Chiffres clés">
      @for (indicateur of indicateurs(); track indicateur.libelle) {
        <li>
          <span class="libelle">{{ indicateur.libelle }}</span>
          <strong>{{ indicateur.valeur }}</strong>
          @if (indicateur.reference) { <span class="reference">{{ libelleReference() }} : {{ indicateur.reference }}</span> }
          <small>{{ indicateur.detail }}</small>
        </li>
      }
    </ul>
  `,
  styles: `
    ul { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 12.5rem), 1fr)); gap: 0.75rem; margin: 0 0 1rem; padding: 0; list-style: none; }
    li { display: grid; align-content: start; gap: 0.25rem; min-width: 0; padding: 1rem; border: 1px solid var(--ept-border);
      border-radius: var(--ept-radius); background: var(--ept-surface); }
    .libelle { color: var(--ept-text-secondary); font-size: 0.8rem; font-weight: 600; }
    strong { color: var(--ept-primary-dark); font-family: var(--ept-font-heading); font-size: 2rem; line-height: 1.1; font-variant-numeric: tabular-nums; }
    .reference { width: fit-content; padding: 0.1rem 0.5rem; border-radius: 999px; background: var(--ept-primary-light);
      color: var(--ept-primary-dark); font-size: 0.75rem; font-weight: 600; }
    small { color: var(--ept-text-secondary); font-size: 0.78rem; line-height: 1.4; }
  `,
})
export class Indicateurs {
  readonly stats = input.required<StatistiquesInsertion>();
  readonly reference = input<StatistiquesInsertion | null>(null);
  readonly libelleReference = input('École');

  protected readonly indicateurs = computed<readonly Indicateur[]>(() => {
    const s = this.stats();
    const r = this.reference();
    const n = effectif;
    return [
      { libelle: 'Taux d’insertion', valeur: pourcentage(s.synthese.tauxInsertion),
        reference: r ? pourcentage(r.synthese.tauxInsertion) : null,
        detail: `${n(s.synthese.enPoste)} en poste, ${n(s.synthese.enRecherche)} en recherche` },
      { libelle: 'Délai médian du premier emploi', valeur: mois(s.delai.medianeMois),
        reference: r ? mois(r.delai.medianeMois) : null,
        detail: `Moyenne ${mois(s.delai.moyenneMois)}, sur ${n(s.delai.base)} premiers emplois` },
      { libelle: 'Embauchés avant ou au diplôme', valeur: pourcentage(s.delai.partAvantDiplome),
        reference: r ? pourcentage(r.delai.partAvantDiplome) : null,
        detail: 'Premier emploi commencé au plus tard le 31 juillet de la sortie' },
      { libelle: 'En poste hors du Sénégal', valeur: pourcentage(partAilleurs(s)),
        reference: r ? pourcentage(partAilleurs(r)) : null,
        detail: `${n(s.zones.afrique)} ailleurs en Afrique, ${n(s.zones.horsAfrique)} hors d’Afrique` },
      { libelle: 'Situation connue', valeur: pourcentage(s.synthese.tauxReponse),
        reference: r ? pourcentage(r.synthese.tauxReponse) : null,
        detail: `${n(s.synthese.diplomes)} diplômés, dont ${n(s.synthese.deduits)} situations déduites du parcours` },
    ];
  });
}
