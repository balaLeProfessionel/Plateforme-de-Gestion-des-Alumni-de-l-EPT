import { DecimalPipe, NgOptimizedImage } from '@angular/common';
import { Component, ElementRef, viewChild } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CHIFFRES_ACCUEIL, PHOTOS_PROMOTIONS, PHOTOS_PROMOTIONS_MIN } from '../contenu-vitrine';

/** Défilement d'un clic sur les flèches, environ une photo et demie. */
const PAS_DEFILEMENT_PX = 440;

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

  protected defiler(sens: -1 | 1): void {
    this.pellicule()?.nativeElement.scrollBy({ left: sens * PAS_DEFILEMENT_PX, behavior: 'smooth' });
  }
}
