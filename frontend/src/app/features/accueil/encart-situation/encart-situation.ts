import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { SITUATIONS } from '../../../core/data/situations';
import { AuthService } from '../../../core/services/auth/auth-service';
import { SituationMembre } from '../../../core/services/models/statistiques.model';
import { StatistiquesService } from '../../../core/services/statistiques/statistiques';

type Etat = 'question' | 'merci' | 'ajouter-poste' | 'ferme';

/**
 * « Où en êtes-vous ? » en haut de l’accueil d’un alumni dont la situation est absente ou date de plus d’un an.
 * Un clic l’enregistre (historique compris) ; « Plus tard » le masque 30 jours, sur tous les appareils.
 */
@Component({
  selector: 'app-encart-situation',
  imports: [RouterLink],
  templateUrl: './encart-situation.html',
  styleUrl: './encart-situation.scss',
})
export class EncartSituation {
  private readonly service = inject(StatistiquesService);
  protected readonly situations = SITUATIONS;
  protected readonly etat = signal<Etat>('ferme');
  protected readonly enCours = signal<string | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly visible = computed(() => this.etat() !== 'ferme');

  constructor() {
    if (inject(AuthService).utilisateur()?.role !== 'ALUMNI') return;
    this.service.maSituation().subscribe({
      next: (situation) => { if (situation.aDemander) this.etat.set('question'); },
      error: () => this.etat.set('ferme'),
    });
  }

  protected declarer(situation: string): void {
    this.enCours.set(situation);
    this.erreur.set(null);
    this.service.declarerSituation(situation).subscribe({
      next: (reponse) => {
        this.enCours.set(null);
        this.etat.set(this.manquePoste(reponse) ? 'ajouter-poste' : 'merci');
      },
      error: (e: HttpErrorResponse) => {
        this.enCours.set(null);
        this.erreur.set(e.error?.message ?? 'L’enregistrement a échoué. Réessayez.');
      },
    });
  }

  protected plusTard(): void {
    this.enCours.set('report');
    this.service.reporterSituation().subscribe({
      next: () => this.etat.set('ferme'),
      error: () => { this.enCours.set(null); this.etat.set('ferme'); },
    });
  }

  protected fermer(): void {
    this.etat.set('ferme');
  }

  /** En poste sans poste en cours dans le parcours : il ne comptera ni dans les secteurs ni dans les pays. */
  private manquePoste(reponse: SituationMembre): boolean {
    return (reponse.situation === 'EN_POSTE' || reponse.situation === 'ENTREPRENEUR') && !reponse.posteEnCours;
  }
}
