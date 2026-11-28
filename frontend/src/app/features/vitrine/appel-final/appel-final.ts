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
      <div class="photo">
        <img [ngSrc]="photo.src" alt="" fill sizes="(min-width: 861px) 100vw, 90vw" [style.object-position]="photo.cadrage" />
      </div>
      <div class="texte">
        <h2 id="titre-rejoindre">Rejoignez l’annuaire de votre école.</h2>
        <p class="note-verification">
          Avec une adresse &#64;ept.edu.sn ou &#64;ept.sn, un compte diplômé ou personnel est vérifié dès la confirmation de l’e&#8209;mail.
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

    // Toujours un espace au-dessus : la carte ne colle ni au bloc sombre ni aux témoignages.
    :host { @include conteneur; display: block; margin-top: 4rem; }
    @include a-partir-de(bureau) { :host { margin-top: 6rem; } }

    section {
      position: relative;
      overflow: hidden;
      border-radius: 1.75rem;
      background: var(--ept-primary-dark);
      color: var(--ept-text-on-dark);
    }

    // Petit écran : la photo forme un bandeau en tête de carte, fondu dans le bleu,
    // et le texte se lit sur fond uni plutôt que sur le visage.
    .photo {
      position: relative;
      aspect-ratio: 4 / 3;
      max-height: 20rem;
      width: 100%;

      img { object-fit: cover; }

      &::after {
        content: '';
        position: absolute;
        inset: 0;
        background: linear-gradient(180deg, rgba(1, 34, 51, 0) 35%, rgba(1, 34, 51, 0.7) 70%, var(--ept-primary-dark));
      }
    }

    .texte {
      position: relative;
      z-index: 1;
      display: flex;
      flex-direction: column;
      gap: 1.25rem;
      max-width: 47.5rem;
      margin-top: -2.5rem;
      padding: 0 1.5rem 2rem;
    }

    h2 { @include titre-section; color: var(--ept-text-on-dark); }
    p { max-width: 50ch; margin: 0; color: var(--ept-primary-light); font-size: 1rem; line-height: 1.6; }
    .actions { display: flex; flex-direction: column; gap: 0.75rem; margin-top: 0.25rem; }
    .bouton-ciel { @include bouton-ciel; }
    .bouton-trait { @include bouton-trait-clair; }

    @include a-partir-de(tablette) {
      .texte { padding: 0 2.5rem 2.75rem; }
      .actions { flex-direction: row; flex-wrap: wrap; }
    }

    // Grand écran : la photo remplit la carte, un voile garde le texte lisible.
    @include a-partir-de(bureau) {
      section { border-radius: 3rem; }

      .photo {
        position: absolute;
        inset: 0;
        aspect-ratio: auto;
        max-height: none;

        &::after { background: linear-gradient(90deg, rgba(1, 34, 51, 0.94) 30%, rgba(1, 34, 51, 0.55) 75%, rgba(1, 34, 51, 0.3)); }
      }

      .texte { gap: 1.625rem; margin-top: 0; padding: 7.5rem 4.5rem; }
      p { font-size: 1.15rem; }
    }
  `,
})
export class AppelFinal {
  protected readonly photo = PHOTO_APPEL_FINAL;
}
