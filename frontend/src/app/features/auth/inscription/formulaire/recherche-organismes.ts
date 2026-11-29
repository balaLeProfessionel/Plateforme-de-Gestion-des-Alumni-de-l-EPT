import { DestroyRef, computed, inject, signal } from '@angular/core';

import { OrganismeSuggestion } from '../../../../core/services/models/organisme.model';
import { EquipeOrganismeService } from '../../../../core/services/organisme/equipe-organisme';

const DELAI_SAISIE_MS = 250;

/**
 * Liste de suggestions du champ « Nom de l’organisme » (#215), au comportement d’une liste déroulante combinée (ARIA
 * combobox) : la saisie propose les organismes existants, flèches pour parcourir, Entrée pour choisir, Échap pour
 * fermer. Choisir un organisme existant évite d’en créer un doublon.
 * À créer dans un contexte d’injection (initialiseur de champ d’un composant).
 */
export class RechercheOrganismes {
  private readonly service = inject(EquipeOrganismeService);
  private minuteur: ReturnType<typeof setTimeout> | undefined;
  private derniere = '';

  readonly suggestions = signal<readonly OrganismeSuggestion[]>([]);
  readonly choisi = signal<OrganismeSuggestion | null>(null);
  readonly actif = signal(-1);
  readonly ouverte = signal(false);
  readonly visible = computed(() => this.ouverte() && this.suggestions().length > 0);

  constructor() {
    inject(DestroyRef).onDestroy(() => clearTimeout(this.minuteur));
  }

  saisir(texte: string): void {
    if (this.choisi() && this.choisi()?.nom !== texte) this.choisi.set(null);
    clearTimeout(this.minuteur);
    const requete = texte.trim();
    this.derniere = requete;
    if (requete.length < 2) {
      this.suggestions.set([]);
      this.actif.set(-1);
      return;
    }
    this.minuteur = setTimeout(() => {
      this.service.organismesARejoindre(requete).subscribe({
        next: (liste) => {
          if (this.derniere !== requete) return;
          this.suggestions.set(liste);
          this.actif.set(-1);
          this.ouverte.set(true);
        },
        error: () => this.suggestions.set([]),
      });
    }, DELAI_SAISIE_MS);
  }

  /** Touche dans le champ ; renvoie l’organisme choisi au clavier, s’il y en a un. */
  clavier(evenement: KeyboardEvent): OrganismeSuggestion | null {
    const liste = this.suggestions();
    if (evenement.key === 'Escape') {
      if (this.visible()) evenement.preventDefault();
      this.fermer();
      return null;
    }
    if (liste.length === 0) return null;
    if (evenement.key === 'ArrowDown' || evenement.key === 'ArrowUp') {
      evenement.preventDefault();
      this.ouverte.set(true);
      const pas = evenement.key === 'ArrowDown' ? 1 : -1;
      this.actif.update((i) => i < 0 ? (pas > 0 ? 0 : liste.length - 1) : (i + pas + liste.length) % liste.length);
      return null;
    }
    if (evenement.key === 'Enter' && this.visible() && this.actif() >= 0) {
      evenement.preventDefault();
      return this.choisir(liste[this.actif()]);
    }
    return null;
  }

  choisir(organisme: OrganismeSuggestion): OrganismeSuggestion {
    this.choisi.set(organisme);
    this.fermer();
    return organisme;
  }

  fermer(): void {
    this.ouverte.set(false);
    this.actif.set(-1);
  }
}
