import { LowerCasePipe, NgOptimizedImage } from '@angular/common';
import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { COLONNES_PIED, SITE_ECOLE } from '../contenu-vitrine';
import { LiensEcole } from '../liens-ecole/liens-ecole';

@Component({
  selector: 'app-pied-vitrine',
  imports: [LowerCasePipe, NgOptimizedImage, RouterLink, LiensEcole],
  templateUrl: './pied-vitrine.html',
  styleUrl: './pied-vitrine.scss',
})
export class PiedVitrine {
  protected readonly annee = new Date().getFullYear();
  protected readonly siteEcole = SITE_ECOLE;
  protected readonly colonnes = COLONNES_PIED;
}
