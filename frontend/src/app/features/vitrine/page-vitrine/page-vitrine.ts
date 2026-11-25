import { ViewportScroller } from '@angular/common';
import { Component, DestroyRef, ElementRef, inject } from '@angular/core';
import { ActualitesVitrine } from '../actualites-vitrine/actualites-vitrine';
import { AppelFinal } from '../appel-final/appel-final';
import { BandeauDevise } from '../bandeau-devise/bandeau-devise';
import { BanniereVitrine } from '../banniere-vitrine/banniere-vitrine';
import { CampusVitrine } from '../campus-vitrine/campus-vitrine';
import { EnteteVitrine } from '../entete-vitrine/entete-vitrine';
import { FonctionnalitesVitrine } from '../fonctionnalites-vitrine/fonctionnalites-vitrine';
import { PiedVitrine } from '../pied-vitrine/pied-vitrine';
import { ProfilsVitrine } from '../profils-vitrine/profils-vitrine';
import { PromotionsVitrine } from '../promotions-vitrine/promotions-vitrine';
import { TemoignagesVitrine } from '../temoignages-vitrine/temoignages-vitrine';

/** Marge sous la barre blanche collante quand on arrive sur une ancre. */
const MARGE_ANCRE_PX = 24;

/** Page publique d'accueil, montrée avant la connexion (route `/`, garde `visiteurGuard`). */
@Component({
  selector: 'app-page-vitrine',
  imports: [
    EnteteVitrine, BanniereVitrine, BandeauDevise, CampusVitrine, FonctionnalitesVitrine, ProfilsVitrine,
    PromotionsVitrine, ActualitesVitrine, TemoignagesVitrine, AppelFinal, PiedVitrine
  ],
  templateUrl: './page-vitrine.html',
  styleUrl: './page-vitrine.scss',
})
export class PageVitrine {
  constructor() {
    // Le défilement vers une ancre ignore `scroll-margin` : on décale de la hauteur de la barre blanche,
    // seule collée en haut une fois la page défilée (la barre bleue de l'école sort de l'écran),
    // le temps que la page est affichée.
    const defilement = inject(ViewportScroller);
    const page = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
    defilement.setOffset(() => [0, (page.querySelector('.barre-principale')?.getBoundingClientRect().height ?? 0) + MARGE_ANCRE_PX]);
    inject(DestroyRef).onDestroy(() => defilement.setOffset([0, 0]));
  }
}
