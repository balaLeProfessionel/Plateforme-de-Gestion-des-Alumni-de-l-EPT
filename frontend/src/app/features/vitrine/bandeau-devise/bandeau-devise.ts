import { Component } from '@angular/core';

/** Bandeau défilant de la devise de l'école ; décoratif, ignoré par les lecteurs d'écran. */
@Component({
  selector: 'app-bandeau-devise',
  host: { 'aria-hidden': 'true' },
  template: `
    <div class="piste">
      @for (copie of copies; track copie) {
        <p>Sagesse<i></i><em>Devoir</em><i></i>Depuis 1973<i></i><em>École Polytechnique de Thiès</em><i></i></p>
      }
    </div>
  `,
  styles: `
    @use 'responsive' as *;

    :host { display: block; overflow: hidden; padding-block: 1.25rem; background: var(--ept-fond-marque); color: var(--ept-text-on-dark); }
    .piste { display: flex; width: max-content; }
    p {
      display: flex; align-items: center; gap: 1.75rem; margin: 0; padding-right: 1.75rem;
      font: 800 2.125rem / 1 var(--ept-font-vitrine); letter-spacing: -0.02em; white-space: nowrap;
    }
    em { font-style: normal; color: var(--ept-sky); }
    i { display: block; width: 0.875rem; height: 0.875rem; border-radius: 50%; background: var(--ept-gold); }

    @include a-partir-de(bureau) {
      :host { padding-block: 1.625rem; }
      p { gap: 2.75rem; padding-right: 2.75rem; font-size: 3.25rem; }
    }

    /* Hors de tout @media : sinon, en production, Angular ne relie pas le nom au @keyframes renommé du composant. */
    .piste { animation: glisse 38s linear infinite; }
    @media (prefers-reduced-motion: reduce) {
      .piste { animation: none; }
    }
    @keyframes glisse { to { transform: translateX(-50%); } }
  `,
})
export class BandeauDevise {
  /** Deux copies identiques : la seconde prend le relais quand la première sort de l'écran. */
  protected readonly copies = [1, 2];
}
