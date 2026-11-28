import { NgOptimizedImage } from '@angular/common';
import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { PHOTOS_CAMPUS, REPERES_CAMPUS } from '../contenu-vitrine';

/** Le campus et ce que l'annuaire permet de retrouver. */
@Component({
  selector: 'app-campus-vitrine',
  imports: [NgOptimizedImage, RouterLink],
  templateUrl: './campus-vitrine.html',
  styleUrl: './campus-vitrine.scss',
})
export class CampusVitrine {
  protected readonly photos = PHOTOS_CAMPUS;
  protected readonly reperes = REPERES_CAMPUS;
}
