import { DOCUMENT } from '@angular/common';
import { effect, inject, Service, signal } from '@angular/core';

export type Theme = 'clair' | 'sombre';

/** Clé du choix mémorisé ; index.html la lit aussi pour poser le thème avant le démarrage d’Angular. */
export const CLE_THEME = 'ept-theme';
export const CLASSE_SOMBRE = 'theme-sombre';

/**
 * Thème courant, lisible sans injection (fonctions pures d’options de graphiques) : un computed qui le lit se
 * recalcule quand le thème change. Seul ThemeService l’écrit.
 */
export const themeActif = signal<Theme>('clair');

/**
 * Thème clair ou sombre de toute la plateforme. Par défaut celui du système ; le choix de la personne est ensuite
 * mémorisé dans le navigateur. Le thème est une classe sur <html> : jetons de couleur, PrimeNG et graphiques la suivent.
 */
@Service()
export class ThemeService {
  private readonly document = inject(DOCUMENT);
  private readonly courant = signal<Theme>(this.initial());
  readonly theme = this.courant.asReadonly();

  constructor() {
    effect(() => {
      themeActif.set(this.courant());
      const sombre = this.courant() === 'sombre';
      const racine = this.document.documentElement;
      racine.classList.toggle(CLASSE_SOMBRE, sombre);
      racine.style.colorScheme = sombre ? 'dark' : 'light';
    });
  }

  basculer(): void {
    const suivant: Theme = this.courant() === 'sombre' ? 'clair' : 'sombre';
    this.courant.set(suivant);
    try {
      this.document.defaultView?.localStorage.setItem(CLE_THEME, suivant);
    } catch {
      // Stockage indisponible (navigation privée) : le thème vaut pour la visite en cours.
    }
  }

  private initial(): Theme {
    const fenetre = this.document.defaultView;
    try {
      const memorise = fenetre?.localStorage.getItem(CLE_THEME);
      if (memorise === 'clair' || memorise === 'sombre') return memorise;
    } catch {
      // Stockage indisponible : on suit le système.
    }
    return fenetre?.matchMedia?.('(prefers-color-scheme: dark)').matches ? 'sombre' : 'clair';
  }
}
