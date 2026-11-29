import { Component, computed, inject } from '@angular/core';
import { ThemeService } from '../../core/theme/theme';

/** Bascule entre thème clair et sombre : la lune propose le sombre, le soleil revient au clair. */
@Component({
  selector: 'app-bouton-theme',
  template: `
    <button type="button" class="bouton-theme" (click)="theme.basculer()" [attr.aria-label]="libelle()" [attr.title]="libelle()"
      [attr.aria-pressed]="sombre()">
      <i class="pi" [class.pi-moon]="!sombre()" [class.pi-sun]="sombre()" aria-hidden="true"></i>
    </button>
  `,
  styles: `
    .bouton-theme { display: grid; place-items: center; width: 2.5rem; height: 2.5rem; border: 0; border-radius: 50%;
      background: transparent; color: var(--ept-primary); cursor: pointer; transition: background 0.15s, color 0.15s; }
    .bouton-theme:hover { background: var(--ept-primary-light); }
    .bouton-theme:active { transform: scale(0.94); }
    .bouton-theme:focus-visible { outline: 2px solid var(--ept-focus-clair); outline-offset: 2px; }
    i { font-size: 1.1rem; }
  `,
})
export class BoutonTheme {
  protected readonly theme = inject(ThemeService);
  protected readonly sombre = computed(() => this.theme.theme() === 'sombre');
  protected readonly libelle = computed(() => (this.sombre() ? 'Passer au thème clair' : 'Passer au thème sombre'));
}
