import { NgOptimizedImage } from '@angular/common';
import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { PROFILS_VITRINE } from '../contenu-vitrine';

/** « Par où commencer ? » : une entrée par profil, chacune mène à la bonne page. */
@Component({
  selector: 'app-profils-vitrine',
  imports: [NgOptimizedImage, RouterLink],
  template: `
    <section id="profils" aria-labelledby="titre-profils">
      <h2 id="titre-profils">Par où commencer ?</h2>
      <ul>
        @for (profil of profils; track profil.titre) {
          <li>
            <a [routerLink]="profil.lien">
              <h3>{{ profil.titre }}</h3>
              <p>{{ profil.description }}<b>{{ profil.action }}</b></p>
              <span class="photo"><img [ngSrc]="profil.photo.src" alt="" fill sizes="(min-width: 861px) 10vw, 20vw" [style.object-position]="profil.photo.cadrage" /></span>
              <span class="rond" aria-hidden="true"><i class="pi pi-arrow-right"></i></span>
            </a>
          </li>
        }
      </ul>
    </section>
  `,
  styleUrl: './profils-vitrine.scss',
})
export class ProfilsVitrine {
  protected readonly profils = PROFILS_VITRINE;
}
