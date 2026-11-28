import { DecimalPipe, NgOptimizedImage } from '@angular/common';
import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

import { CHIFFRES_ACCUEIL, PHOTOS_BANNIERE, TETES_BANNIERE } from '../contenu-vitrine';

/** Titre de la page, deux entrées (annuaire, inscription) et photos en arches. */
@Component({
  selector: 'app-banniere-vitrine',
  imports: [DecimalPipe, NgOptimizedImage, RouterLink],
  templateUrl: './banniere-vitrine.html',
  styleUrl: './banniere-vitrine.scss',
})
export class BanniereVitrine {
  protected readonly photos = PHOTOS_BANNIERE;
  protected readonly tetes = TETES_BANNIERE;
  protected readonly diplomes = CHIFFRES_ACCUEIL.find((chiffre) => chiffre.libelle === 'diplômés');
}
