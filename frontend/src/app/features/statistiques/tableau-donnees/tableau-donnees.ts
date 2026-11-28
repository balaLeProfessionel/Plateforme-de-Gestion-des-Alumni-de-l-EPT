import { Component, input } from '@angular/core';

/** Les chiffres d’un graphique en tableau, repliés sous « Voir les données » : lisibles sans la couleur. */
@Component({
  selector: 'app-tableau-donnees',
  template: `
    <details>
      <summary>Voir les données</summary>
      <div class="defilement">
        <table>
          <caption class="sr-only">{{ titre() }}</caption>
          <thead><tr>@for (colonne of colonnes(); track $index) { <th scope="col">{{ colonne }}</th> }</tr></thead>
          <tbody>
            @for (ligne of lignes(); track $index) {
              <tr>@for (cellule of ligne; track $index) {
                @if ($first) { <th scope="row">{{ cellule }}</th> } @else { <td>{{ cellule }}</td> }
              }</tr>
            }
          </tbody>
        </table>
      </div>
    </details>
  `,
  styles: `
    :host { display: block; margin-top: 0.75rem; }
    summary { width: fit-content; color: var(--ept-primary); font-size: 0.85rem; font-weight: 600; cursor: pointer; border-radius: 4px; }
    summary:focus-visible { outline: 2px solid var(--ept-focus-clair); outline-offset: 2px; }
    .defilement { margin-top: 0.5rem; overflow-x: auto; }
    table { width: 100%; border-collapse: collapse; font-size: 0.85rem; font-variant-numeric: tabular-nums; }
    th, td { padding: 0.4rem 0.6rem; border-bottom: 1px solid var(--ept-border); text-align: right; white-space: nowrap; }
    th:first-child { text-align: left; white-space: normal; }
    thead th { color: var(--ept-text-secondary); font-weight: 600; }
    tbody th { color: var(--ept-text); font-weight: 500; }
    .sr-only { position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0 0 0 0); white-space: nowrap; }
  `,
})
export class TableauDonnees {
  readonly titre = input.required<string>();
  readonly colonnes = input.required<readonly string[]>();
  readonly lignes = input.required<readonly (readonly string[])[]>();
}
