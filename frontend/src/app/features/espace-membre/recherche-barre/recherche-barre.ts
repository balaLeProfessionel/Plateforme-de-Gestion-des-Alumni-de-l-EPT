import { Component, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

/**
 * Recherche de la barre du haut : envoie vers la recherche du site (pages et diplômés), `/recherche?q=…`.
 * Sur téléphone, une loupe mène directement à cette page, qui a son propre champ.
 */
@Component({
  selector: 'app-recherche-barre',
  imports: [RouterLink],
  template: `
    <form class="recherche" role="search" (submit)="lancer($event)">
      <label for="recherche-barre" class="sr-only">Rechercher sur la plateforme</label>
      <i class="pi pi-search" aria-hidden="true"></i>
      <input id="recherche-barre" type="search" autocomplete="off" placeholder="Rechercher un diplômé, une page…"
        [value]="texte()" (input)="saisir($event)" />
    </form>
    <a class="loupe" routerLink="/recherche" aria-label="Rechercher" title="Rechercher">
      <i class="pi pi-search" aria-hidden="true"></i>
    </a>
  `,
  styles: `
    @use 'responsive' as *;
    :host { display: flex; flex: 1 1 auto; align-items: center; justify-content: flex-end; min-width: 0; }
    .recherche { position: relative; display: none; flex: 1 1 auto; align-items: center; min-width: 0; max-width: 34rem; }
    .recherche i { position: absolute; left: 0.95rem; color: var(--ept-text-secondary); font-size: 0.9rem; pointer-events: none; }
    input { width: 100%; height: 2.5rem; padding: 0 1rem 0 2.5rem; border: 1px solid var(--ept-border); border-radius: 999px;
      background: var(--ept-bg); color: var(--ept-text); font: inherit; font-size: 0.9rem; transition: border-color 0.15s, background 0.15s; }
    input::placeholder { color: var(--ept-text-secondary); }
    input:hover { border-color: var(--ept-border-champ); }
    input:focus { border-color: var(--ept-primary); background: var(--ept-surface); outline: 2px solid var(--ept-focus-clair); outline-offset: 1px; }
    .loupe { display: grid; place-items: center; width: 2.5rem; height: 2.5rem; border-radius: 50%; color: var(--ept-primary);
      text-decoration: none; transition: background 0.15s; }
    .loupe:hover { background: var(--ept-primary-light); }
    .loupe:focus-visible { outline: 2px solid var(--ept-focus-clair); outline-offset: 2px; }
    .sr-only { position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0 0 0 0); white-space: nowrap; }
    @include a-partir-de(tablette) {
      :host { justify-content: flex-start; }
      .recherche { display: flex; }
      .loupe { display: none; }
    }
  `,
})
export class RechercheBarre {
  private readonly router = inject(Router);
  protected readonly texte = signal('');

  protected saisir(evenement: Event): void {
    this.texte.set(evenement.target instanceof HTMLInputElement ? evenement.target.value : '');
  }

  protected lancer(evenement: Event): void {
    evenement.preventDefault();
    const q = this.texte().trim();
    void this.router.navigate(['/recherche'], { queryParams: q ? { q } : {} });
  }
}
