import { LowerCasePipe, NgOptimizedImage } from '@angular/common';
import { Component, ElementRef, inject, signal } from '@angular/core';
import { IsActiveMatchOptions, RouterLink, RouterLinkActive } from '@angular/router';
import { LIENS_NAVIGATION } from '../contenu-vitrine';

/** Barre flottante des pages publiques ; sous le palier large, les liens passent dans le menu. */
@Component({
  selector: 'app-entete-vitrine',
  imports: [LowerCasePipe, NgOptimizedImage, RouterLink, RouterLinkActive],
  templateUrl: './entete-vitrine.html',
  styleUrl: './entete-vitrine.scss',
  host: {
    '(document:click)': 'fermerSiExterieur($event)',
    '(keydown.escape)': 'fermerDepuisClavier()',
    '(focusout)': 'fermerSiFocusSort($event)',
  },
})
export class EnteteVitrine {
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  protected readonly liens = LIENS_NAVIGATION;
  protected readonly menuMobileOuvert = signal(false);
  /** « / » ne doit pas rester actif sur toutes les pages, ni sans son ancre. */
  protected readonly correspondanceExacte: IsActiveMatchOptions = {
    paths: 'exact', queryParams: 'ignored', fragment: 'exact', matrixParams: 'ignored'
  };

  protected basculerMenuMobile(): void {
    this.menuMobileOuvert.update((ouvert) => !ouvert);
  }

  protected fermer(): void {
    this.menuMobileOuvert.set(false);
  }

  protected fermerSiExterieur(evenement: Event): void {
    if (!this.dansLeMenu(evenement.target as Node)) this.fermer();
  }

  /** Au clavier, quitter le menu le referme. */
  protected fermerSiFocusSort(evenement: FocusEvent): void {
    const suivant = evenement.relatedTarget as Node | null;
    if (suivant && !this.dansLeMenu(suivant)) this.fermer();
  }

  /** Échap referme le menu et rend le focus à son bouton, pour ne pas perdre la position. */
  protected fermerDepuisClavier(): void {
    if (!this.menuMobileOuvert()) return;
    this.fermer();
    this.hote.querySelector<HTMLElement>('.bouton-menu')?.focus();
  }

  private dansLeMenu(noeud: Node): boolean {
    return ['.rubriques', '.bouton-menu'].some((selecteur) => this.hote.querySelector(selecteur)?.contains(noeud));
  }
}
