import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { RouterLink } from '@angular/router';

import { CompteOrganismeAdmin, LIBELLES_ROLE_ORGANISME, OrganismeAdmin } from '../../../core/services/models/equipe-organisme.model';
import { AdminOrganismesService } from '../../../core/services/organisme/admin-organismes';

const STATUTS: Record<CompteOrganismeAdmin['statut'], string> = { ACTIF: 'Actif', EN_ATTENTE: 'En attente', SUSPENDU: 'Désactivé' };

/** Fiche d’un organisme vue par l’administration (#215) : les comptes qui le représentent et les demandes en attente. */
@Component({
  selector: 'app-comptes-organisme-admin',
  imports: [RouterLink],
  template: `
    <section class="section-detail" aria-labelledby="titre-comptes-organisme">
      <h2 id="titre-comptes-organisme">Comptes de l’organisme</h2>
      @if (erreur()) {
        <p class="non-renseigne" role="alert">Les comptes n’ont pas pu être chargés.
          <button type="button" class="lien" (click)="charger(organismeId())">Réessayer</button></p>
      } @else if (fiche(); as f) {
        @if (f.comptes.length === 0) {
          <p class="non-renseigne">Aucun compte ne représente cet organisme.</p>
        } @else {
          <ul class="comptes">
            @for (compte of f.comptes; track compte.id) {
              <li><a [routerLink]="['/admin/comptes', compte.id]">{{ nom(compte) }}</a>
                <span>{{ compte.role ? libelles[compte.role] : '—' }} · {{ statuts[compte.statut] }}</span></li>
            }
          </ul>
        }
        @if (f.demandes.length > 0) {
          <h3>Demandes en attente</h3>
          <ul class="comptes">
            @for (compte of f.demandes; track compte.id) {
              <li><a [routerLink]="['/admin/comptes', compte.id]">{{ nom(compte) }}</a><span>{{ compte.email }}</span></li>
            }
          </ul>
        }
        <a routerLink="/admin/organismes" class="lien">Organismes en double</a>
      } @else {
        <p class="non-renseigne" role="status">Chargement des comptes…</p>
      }
    </section>
  `,
  styles: `
    .section-detail { border-radius: var(--ept-radius); min-width: 0; padding: 1.5rem; border: 1px solid var(--ept-border); background: white; }
    h2 { margin: 0; font-size: 1.25rem; }
    h3 { margin: 1rem 0 0; font-size: 1rem; }
    .comptes { display: grid; gap: 0; margin: 0.75rem 0; padding: 0; list-style: none; }
    .comptes li { display: grid; gap: 0.15rem; padding: 0.6rem 0; overflow-wrap: anywhere; }
    .comptes li + li { border-top: 1px solid var(--ept-border); }
    .comptes a, .lien { color: var(--ept-primary); font-weight: 600; }
    .comptes span { color: var(--ept-text-secondary); font-size: 0.85rem; }
    .non-renseigne { margin: 1rem 0 0; color: var(--ept-text-secondary); }
    button.lien { padding: 0; border: none; background: none; font: inherit; text-decoration: underline; cursor: pointer; }
    @media (max-width: 560px) { .section-detail { padding: 1.2rem; } }
  `,
})
export class ComptesOrganismeAdmin {
  private readonly service = inject(AdminOrganismesService);

  readonly organismeId = input.required<string>();

  protected readonly libelles = LIBELLES_ROLE_ORGANISME;
  protected readonly statuts = STATUTS;
  protected readonly fiche = signal<OrganismeAdmin | null>(null);
  protected readonly erreur = signal(false);

  constructor() {
    effect(() => {
      const id = this.organismeId();
      untracked(() => this.charger(id));
    });
  }

  protected charger(id: string): void {
    this.erreur.set(false);
    this.fiche.set(null);
    this.service.fiche(id).subscribe({
      next: (fiche) => this.fiche.set(fiche),
      error: () => this.erreur.set(true),
    });
  }

  protected nom(compte: CompteOrganismeAdmin): string {
    return [compte.prenom, compte.nom].filter(Boolean).join(' ');
  }
}
