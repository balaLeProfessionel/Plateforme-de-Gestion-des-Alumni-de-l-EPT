import { Component, input, output } from '@angular/core';
import { DiplomeStatistiques } from '../../../core/services/models/statistiques.model';

/** Cycle (boutons) et promotion (liste) d’une section ; chaque section a les siens. */
@Component({
  selector: 'app-filtres-statistiques',
  template: `
    <div class="filtres" role="search" [attr.aria-label]="'Filtrer : ' + nom()">
      <div class="cycles" role="group" [attr.aria-label]="'Cycle · ' + nom()">
        <button type="button" [attr.aria-pressed]="diplome() === null" (click)="cycle.emit(null)">Tous</button>
        @for (c of cycles(); track c.cle) {
          <button type="button" [attr.aria-pressed]="diplome() === c.cle" (click)="cycle.emit(c.cle)">{{ c.libelle }}</button>
        }
      </div>
      <div class="champ">
        <label [for]="identifiant() + '-promotion'">Promotion</label>
        <select [id]="identifiant() + '-promotion'" (change)="choisirPromotion($event)">
          <option value="" [selected]="promotion() === null">Toutes</option>
          @for (annee of promotions(); track annee) {
            <option [value]="annee" [selected]="annee === promotion()">{{ annee }}</option>
          }
        </select>
      </div>
      @if (exportable()) {
        <div class="export" role="group" [attr.aria-label]="'Exporter : ' + nom()">
          <button type="button" class="exporter" [disabled]="exportEnCours() !== null" (click)="exporter.emit('excel')">
            <i class="pi pi-file-excel" aria-hidden="true"></i>{{ exportEnCours() === 'excel' ? 'Préparation…' : 'Excel' }}
          </button>
          <button type="button" class="exporter" [disabled]="exportEnCours() !== null" (click)="exporter.emit('pdf')">
            <i class="pi pi-file-pdf" aria-hidden="true"></i>{{ exportEnCours() === 'pdf' ? 'Préparation…' : 'PDF' }}
          </button>
        </div>
      }
      @if (erreurExport(); as message) { <p class="erreur" role="alert">{{ message }}</p> }
    </div>
  `,
  styles: `
    @use 'responsive' as *;
    .filtres { display: grid; gap: 0.75rem; margin: 0 0 1rem; padding: 0.85rem 1rem; border: 1px solid var(--ept-border);
      border-radius: var(--ept-radius); background: var(--ept-surface); }
    .cycles { display: flex; gap: 0.4rem; overflow-x: auto; padding-bottom: 2px; }
    button { flex: none; min-height: 2.4rem; padding: 0 1rem; border: 1px solid var(--ept-border-champ); border-radius: 999px;
      background: var(--ept-surface); color: var(--ept-text); font: inherit; font-size: 0.875rem; font-weight: 600; cursor: pointer; }
    button[aria-pressed='true'] { border-color: var(--ept-primary); background: var(--ept-primary); color: var(--ept-text-on-primary); }
    .champ { display: grid; gap: 0.3rem; min-width: 0; }
    label { color: var(--ept-text-secondary); font-size: 0.8rem; font-weight: 600; }
    select { width: 100%; min-height: 2.6rem; padding: 0 0.75rem; border: 1px solid var(--ept-border-champ);
      border-radius: var(--ept-radius-sm); background: var(--ept-surface); color: var(--ept-text); font: inherit; }
    .export { display: flex; gap: 0.4rem; }
    .exporter { display: inline-flex; align-items: center; gap: 0.4rem; border-radius: var(--ept-radius-sm); color: var(--ept-primary); }
    .exporter:disabled { cursor: progress; opacity: 0.6; }
    .erreur { grid-column: 1 / -1; margin: 0; color: var(--ept-error-dark); font-size: 0.85rem; }
    button:focus-visible, select:focus-visible { outline: 2px solid var(--ept-focus-clair); outline-offset: 2px; }
    @include a-partir-de(tablette) { .filtres { grid-template-columns: minmax(0, 1fr) 12rem auto; align-items: end; } }
  `,
})
export class FiltresStatistiques {
  /** Ce que filtrent ces contrôles (« l’école », « Génie Civil »), pour les lecteurs d’écran. */
  readonly nom = input.required<string>();
  readonly identifiant = input.required<string>();
  readonly cycles = input.required<readonly { cle: DiplomeStatistiques; libelle: string }[]>();
  readonly promotions = input.required<readonly number[]>();
  readonly diplome = input<DiplomeStatistiques | null>(null);
  readonly promotion = input<number | null>(null);
  /** Les boutons d’export (administration seulement). */
  readonly exportable = input(false);
  readonly exportEnCours = input<'excel' | 'pdf' | null>(null);
  readonly erreurExport = input<string | null>(null);
  readonly exporter = output<'excel' | 'pdf'>();
  readonly cycle = output<DiplomeStatistiques | null>();
  readonly promotionChoisie = output<number | null>();

  protected choisirPromotion(evenement: Event): void {
    const valeur = evenement.target instanceof HTMLSelectElement ? evenement.target.value : '';
    this.promotionChoisie.emit(valeur ? Number(valeur) : null);
  }
}
