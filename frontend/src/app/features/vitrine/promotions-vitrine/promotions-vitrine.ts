import { DecimalPipe, NgOptimizedImage } from '@angular/common';
import { afterNextRender, Component, DestroyRef, ElementRef, inject, signal, viewChild } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CHIFFRES_ACCUEIL, PHOTOS_PROMOTIONS, PHOTOS_PROMOTIONS_MIN } from '../contenu-vitrine';

/** Défilement d'un clic sur les flèches, environ une photo et demie. */
const PAS_DEFILEMENT_PX = 440;
/** Tolérance d'arrondi du défilement, en pixels. */
const TOLERANCE_PX = 2;

/** Pellicule des photos de promotion, puis les chiffres de l'école. */
@Component({
  selector: 'app-promotions-vitrine',
  imports: [DecimalPipe, NgOptimizedImage, RouterLink],
  templateUrl: './promotions-vitrine.html',
  styleUrl: './promotions-vitrine.scss',
})
export class PromotionsVitrine {
  protected readonly photos = PHOTOS_PROMOTIONS;
  protected readonly affichee = PHOTOS_PROMOTIONS.length >= PHOTOS_PROMOTIONS_MIN;
  protected readonly chiffres = CHIFFRES_ACCUEIL;
  protected readonly provisoires = CHIFFRES_ACCUEIL.filter((chiffre) => chiffre.provisoire).map((chiffre) => chiffre.libelle);

  private readonly pellicule = viewChild<ElementRef<HTMLElement>>('pellicule');
  /** Bornes de la pellicule : la flèche correspondante est alors désactivée. */
  protected readonly auDebut = signal(true);
  protected readonly aLaFin = signal(false);

  constructor() {
    const destruction = inject(DestroyRef);
    // Les photos se chargent après le premier rendu : on remesure dès que la pellicule ou une photo change de taille.
    afterNextRender(() => {
      const element = this.pellicule()?.nativeElement;
      this.mesurer();
      if (!element || typeof ResizeObserver === 'undefined') return;
      const observateur = new ResizeObserver(() => this.mesurer());
      observateur.observe(element);
      for (const photo of Array.from(element.children)) observateur.observe(photo);
      destruction.onDestroy(() => observateur.disconnect());
    });
  }

  protected defiler(sens: -1 | 1): void {
    if (sens === -1 ? this.auDebut() : this.aLaFin()) return;
    this.pellicule()?.nativeElement.scrollBy({ left: sens * PAS_DEFILEMENT_PX, behavior: 'smooth' });
  }

  protected mesurer(): void {
    const element = this.pellicule()?.nativeElement;
    if (!element) return;
    this.auDebut.set(element.scrollLeft <= TOLERANCE_PX);
    this.aLaFin.set(element.scrollLeft + element.clientWidth >= element.scrollWidth - TOLERANCE_PX);
  }
}
