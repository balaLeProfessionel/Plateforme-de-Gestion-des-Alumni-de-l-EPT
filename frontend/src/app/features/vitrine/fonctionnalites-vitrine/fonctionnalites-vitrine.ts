import { NgOptimizedImage } from '@angular/common';
import { Component, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { VOLETS_PLATEFORME } from '../contenu-vitrine';

/** Les modules de la plateforme en volets photo : un seul est ouvert à la fois, au survol, au clic ou au focus. */
@Component({
  selector: 'app-fonctionnalites-vitrine',
  imports: [NgOptimizedImage, RouterLink],
  templateUrl: './fonctionnalites-vitrine.html',
  styleUrl: './fonctionnalites-vitrine.scss',
})
export class FonctionnalitesVitrine {
  protected readonly volets = VOLETS_PLATEFORME;
  protected readonly actif = signal(0);

  protected ouvrir(index: number): void {
    this.actif.set(index);
  }
}
