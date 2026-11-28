import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { EnquetesService } from '../../../core/services/enquetes/enquetes';
import { EnqueteARemplir } from '../../../core/services/models/enquete.model';

/**
 * Enquêtes ouvertes que le membre n’a pas encore envoyées (#53), en tête de l’accueil.
 * Rien ne s’affiche s’il n’y en a pas, ni si le chargement échoue : le fil reste la page principale.
 */
@Component({
  selector: 'app-bandeau-enquetes',
  imports: [DatePipe, RouterLink],
  template: `
    @if (enquetes().length) {
      <section class="bandeau" aria-labelledby="titre-enquetes">
        <h2 id="titre-enquetes"><i class="pi pi-clipboard" aria-hidden="true"></i>
          {{ enquetes().length > 1 ? 'Des enquêtes attendent votre réponse' : 'Une enquête attend votre réponse' }}</h2>
        <ul>
          @for (enquete of enquetes(); track enquete.campagneId) {
            <li>
              <a [routerLink]="['/enquetes', enquete.campagneId]">{{ enquete.titre }}</a>
              <span class="echeance">{{ enquete.commencee ? 'Commencée · ' : '' }}jusqu’au {{ enquete.dateCloture | date: 'd MMMM' }}</span>
            </li>
          }
        </ul>
      </section>
    }
  `,
  styles: `
    .bandeau { margin-bottom: 1rem; padding: 0.9rem 1rem; border: 1px solid var(--ept-primary-light); border-left: 4px solid var(--ept-primary);
      border-radius: var(--ept-radius); background: var(--ept-primary-light); }
    h2 { display: flex; align-items: center; gap: 0.5rem; margin: 0 0 0.5rem; color: var(--ept-primary-dark); font-size: 1rem; }
    ul { display: grid; gap: 0.4rem; margin: 0; padding: 0; list-style: none; }
    li { display: flex; flex-wrap: wrap; align-items: baseline; gap: 0.2rem 0.6rem; min-width: 0; }
    a { color: var(--ept-primary-dark); font-weight: 700; overflow-wrap: anywhere; }
    a:focus-visible { outline: 2px solid var(--ept-focus-clair); outline-offset: 2px; }
    .echeance { color: var(--ept-text-secondary); font-size: 0.85rem; }
  `,
})
export class BandeauEnquetes {
  protected readonly enquetes = signal<EnqueteARemplir[]>([]);

  constructor() {
    inject(EnquetesService).aRemplir().subscribe({ next: (enquetes) => this.enquetes.set(enquetes), error: () => undefined });
  }
}
