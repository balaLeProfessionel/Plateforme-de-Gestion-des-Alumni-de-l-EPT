import { afterNextRender, Component, DestroyRef, effect, ElementRef, inject, input, viewChild } from '@angular/core';
import { chargerEcharts, Echarts, OptionsGraphique } from './echarts';

type Instance = ReturnType<Echarts['init']>;

/**
 * Un graphique ECharts. La description résume ce qu’il montre pour les lecteurs d’écran ; les chiffres exacts sont
 * dans le tableau « Voir les données » qui l’accompagne.
 */
@Component({
  selector: 'app-graphique',
  template: `
    <div class="defilement" [attr.tabindex]="largeurMinimale() ? 0 : null"
      [attr.aria-label]="largeurMinimale() ? 'Graphique à faire défiler horizontalement' : null">
      <div #zone class="zone" role="img" [attr.aria-label]="description()" [style.min-width]="largeurMinimale()"></div>
    </div>
  `,
  styles: `
    :host { display: block; min-width: 0; }
    /* contain: la largeur minimale du graphique ne remonte pas aux parents : seul ce bloc défile, pas la page. */
    .defilement { width: 100%; overflow-x: auto; overscroll-behavior-x: contain; contain: inline-size; border-radius: 4px; }
    .defilement:focus-visible { outline: 2px solid var(--ept-focus-clair); outline-offset: 2px; }
    .zone { width: 100%; height: var(--hauteur-graphique, 18rem); }
  `,
  host: { '[style.--hauteur-graphique]': 'hauteur()' },
})
export class Graphique {
  readonly options = input.required<OptionsGraphique>();
  readonly description = input.required<string>();
  readonly hauteur = input('18rem');
  /** Largeur en dessous de laquelle le graphique défile au lieu de se tasser (beaucoup de promotions). */
  readonly largeurMinimale = input<string | null>(null);
  /** Préparation avant le premier rendu (enregistrer la carte du monde). */
  readonly preparer = input<((echarts: Echarts) => Promise<void>) | null>(null);

  private readonly zone = viewChild.required<ElementRef<HTMLDivElement>>('zone');
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);
  private instance: Instance | null = null;
  private detruit = false;

  constructor() {
    const destroyRef = inject(DestroyRef);
    let observateur: ResizeObserver | null = null;
    afterNextRender(() => {
      void this.initialiser().then(() => {
        if (!this.instance || typeof ResizeObserver === 'undefined') return;
        observateur = new ResizeObserver(() => this.instance?.resize());
        observateur.observe(this.zone().nativeElement);
      });
    });
    effect(() => {
      const options = this.options();
      this.instance?.setOption(options, { notMerge: true });
    });
    destroyRef.onDestroy(() => {
      this.detruit = true;
      observateur?.disconnect();
      this.instance?.dispose();
    });
  }

  /** Titre de la carte qui contient le graphique (son h3), pour le rapport PDF. */
  titre(): string {
    return this.hote.nativeElement.closest('section')?.querySelector('h3')?.textContent?.trim() || this.description();
  }

  /**
   * Le graphique en PNG (base64, fond blanc, résolution doublée) pour le rapport PDF, ou null s’il n’est pas dessiné.
   * Le rendu SVG ne donne qu’une image SVG : elle est redessinée dans un canevas.
   */
  async imagePng(): Promise<string | null> {
    const instance = this.instance;
    if (!instance) return null;
    const largeur = instance.getWidth();
    const hauteur = instance.getHeight();
    const svg = instance.getDataURL({ type: 'svg' });
    const image = new Image();
    await new Promise<void>((fini, echec) => { image.onload = () => fini(); image.onerror = () => echec(); image.src = svg; });
    const canevas = document.createElement('canvas');
    canevas.width = largeur * 2;
    canevas.height = hauteur * 2;
    const contexte = canevas.getContext('2d');
    if (!contexte) return null;
    contexte.fillStyle = '#FFFFFF';
    contexte.fillRect(0, 0, canevas.width, canevas.height);
    contexte.drawImage(image, 0, 0, canevas.width, canevas.height);
    return canevas.toDataURL('image/png').replace(/^data:image\/png;base64,/, '');
  }

  private async initialiser(): Promise<void> {
    try {
      const echarts = await chargerEcharts();
      await this.preparer()?.(echarts);
      if (this.detruit) return;
      this.instance = echarts.init(this.zone().nativeElement, null, { renderer: 'svg' });
      this.instance.setOption(this.options(), { notMerge: true });
    } catch {
      // Sans graphique (carte introuvable, environnement de test), le tableau des données reste lisible.
    }
  }
}
