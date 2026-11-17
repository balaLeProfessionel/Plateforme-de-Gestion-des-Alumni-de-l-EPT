import { DecimalPipe, NgOptimizedImage } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { form, FormField } from '@angular/forms/signals';
import { Router, RouterLink } from '@angular/router';

import { assezDeLettres } from '../../../core/services/annuaire/annuaire';
import { CHIFFRES_ACCUEIL, PHOTOS_BANNIERE, TETES_BANNIERE } from '../contenu-vitrine';

/** Titre de la page, recherche d'un diplômé et photos en arches. */
@Component({
  selector: 'app-banniere-vitrine',
  imports: [DecimalPipe, FormField, NgOptimizedImage, RouterLink],
  templateUrl: './banniere-vitrine.html',
  styleUrl: './banniere-vitrine.scss',
})
export class BanniereVitrine {
  private readonly router = inject(Router);

  protected readonly photos = PHOTOS_BANNIERE;
  protected readonly tetes = TETES_BANNIERE;
  protected readonly diplomes = CHIFFRES_ACCUEIL.find((chiffre) => chiffre.libelle === 'diplômés');

  private readonly modele = signal({ recherche: '' });
  protected readonly formulaire = form(this.modele);

  /** Mène à l'annuaire public, qui lance la recherche à partir de 3 lettres. */
  protected rechercher(evenement: Event): void {
    evenement.preventDefault();
    const recherche = this.modele().recherche.trim();
    void this.router.navigate(['/annuaire-diplomes'], {
      queryParams: assezDeLettres(recherche) ? { recherche } : {}
    });
  }
}
