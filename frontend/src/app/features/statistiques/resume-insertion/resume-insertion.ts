import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { StatistiquesInsertion } from '../../../core/services/models/statistiques.model';
import { StatistiquesService } from '../../../core/services/statistiques/statistiques';
import { effectif, pourcentage } from '../format';

/** Carte du tableau de bord : taux d’insertion et situation connue de toute l’école, lien vers les statistiques. */
@Component({
  selector: 'app-resume-insertion',
  imports: [RouterLink],
  template: `
    <div class="titre-carte">
      <h2 id="titre-insertion">Insertion des diplômés</h2>
      <a routerLink="/statistiques">Toutes les statistiques</a>
    </div>
    @if (stats(); as s) {
      <dl>
        <div><dt>Taux d’insertion</dt><dd>{{ pourcentage(s.synthese.tauxInsertion) }}</dd></div>
        <div><dt>Situation connue</dt><dd>{{ pourcentage(s.synthese.tauxReponse) }}</dd></div>
        <div><dt>Diplômés</dt><dd>{{ effectif(s.synthese.diplomes) }}</dd></div>
      </dl>
    } @else if (erreur()) {
      <p class="vide">Indicateurs indisponibles pour le moment.</p>
    } @else {
      <p class="vide" aria-busy="true">Chargement des indicateurs…</p>
    }
  `,
  styles: `
    :host { display: block; }
    .titre-carte { display: flex; flex-wrap: wrap; align-items: baseline; justify-content: space-between; gap: 0.25rem 1rem; }
    h2 { margin: 0; color: var(--ept-primary-dark); font-size: 1.05rem; }
    a { color: var(--ept-primary); font-size: 0.85rem; font-weight: 600; }
    dl { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 0.75rem; margin: 1rem 0 0; }
    dt { color: var(--ept-text-secondary); font-size: 0.78rem; }
    dd { margin: 0.15rem 0 0; color: var(--ept-primary-dark); font-size: 1.5rem; font-weight: 700; font-variant-numeric: tabular-nums; }
    .vide { margin: 0.75rem 0 0; color: var(--ept-text-secondary); font-size: 0.9rem; }
  `,
})
export class ResumeInsertion {
  protected readonly stats = signal<StatistiquesInsertion | null>(null);
  protected readonly erreur = signal(false);
  protected readonly pourcentage = pourcentage;
  protected readonly effectif = effectif;

  constructor() {
    inject(StatistiquesService).insertion({ filiere: null, promotion: null, diplome: null }).subscribe({
      next: (stats) => this.stats.set(stats),
      error: () => this.erreur.set(true),
    });
  }
}
