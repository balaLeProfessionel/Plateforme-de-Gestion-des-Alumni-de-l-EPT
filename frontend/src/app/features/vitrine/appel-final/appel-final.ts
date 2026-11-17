import { NgOptimizedImage } from '@angular/common';
import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { PHOTO_APPEL_FINAL } from '../contenu-vitrine';

/** Dernière invitation à créer un compte, sur une grande photo. */
@Component({
  selector: 'app-appel-final',
  imports: [NgOptimizedImage, RouterLink],
  template: `
    <section id="rejoindre" aria-labelledby="titre-rejoindre">
      <img [ngSrc]="photo.src" alt="" fill sizes="100vw" [style.object-position]="photo.cadrage" />
      <div class="texte">
        <h2 id="titre-rejoindre">Rejoignez l’annuaire de votre école.</h2>
        <p class="note-verification">
          Avec une adresse &#64;ept.edu.sn ou &#64;ept.sn, un compte diplômé ou personnel est vérifié dès la confirmation de l’e-mail.
          Les autres comptes sont vérifiés par l’administration de l’EPT.
        </p>
        <div class="actions">
          <a class="bouton-ciel" routerLink="/inscription">Créer mon compte</a>
          <a class="bouton-trait" routerLink="/annuaire-diplomes">Rechercher un diplômé</a>
        </div>
      </div>
    </section>
  `,
  styles: `
    @use 'responsive' as *;
    @use '../vitrine' as *;

    :host { @include conteneur; display: block; }

    section {
      position: relative;
      overflow: hidden;
      border-radius: 2rem;
      background: var(--ept-primary-dark);
      color: var(--ept-text-on-dark);

      img { object-fit: cover; }

      // Voile : le texte blanc reste lisible quelle que soit la photo.
      &::after {
        content: '';
        position: absolute;
        inset: 0;
        background: linear-gradient(90deg, rgba(1, 34, 51, 0.94) 30%, rgba(1, 34, 51, 0.55) 75%, rgba(1, 34, 51, 0.3));
      }
    }

    .texte {
      position: relative;
      z-index: 1;
      display: flex;
      flex-direction: column;
      gap: 1.625rem;
      max-width: 47.5rem;
      padding: 5rem 1.75rem;
    }

    h2 { @include titre-section; color: var(--ept-text-on-dark); }
    p { max-width: 50ch; margin: 0; color: var(--ept-primary-light); font-size: 1.15rem; line-height: 1.6; }
    .actions { display: flex; flex-wrap: wrap; gap: 0.875rem; }
    .bouton-ciel { @include bouton-ciel; }
    .bouton-trait { @include bouton-trait-clair; }

    @include a-partir-de(bureau) {
      section { border-radius: 3rem; }
      .texte { padding: 7.5rem 4.5rem; }
    }
  `,
})
export class AppelFinal {
  protected readonly photo = PHOTO_APPEL_FINAL;
}
