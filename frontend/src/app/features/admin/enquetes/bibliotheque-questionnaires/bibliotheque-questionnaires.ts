import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, OnInit, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { QuestionnairesService } from '../../../../core/services/enquetes/questionnaires';
import { ResumeQuestionnaire } from '../../../../core/services/models/enquete.model';
import { Page } from '../../../../core/services/models/mentorat.model';
import { PageAdmin } from '../../page-admin/page-admin';
import { PaginationAdmin } from '../../pagination-admin/pagination-admin';

/**
 * Bibliothèque des questionnaires d’enquête (#52) : le modèle fourni d’office en tête, puis les plus récents.
 * Un questionnaire se duplique pour être réutilisé ; il ne se supprime que s’il n’est ni modèle ni verrouillé.
 */
@Component({
  selector: 'app-bibliotheque-questionnaires',
  imports: [DatePipe, RouterLink, PageAdmin, PaginationAdmin],
  templateUrl: './bibliotheque-questionnaires.html',
  styleUrls: ['../../formulaire-admin.scss', '../../etats-admin.scss', './bibliotheque-questionnaires.scss'],
})
export class BibliothequeQuestionnaires implements OnInit {
  private readonly service = inject(QuestionnairesService);
  private readonly router = inject(Router);

  protected readonly resultat = signal<Page<ResumeQuestionnaire> | null>(null);
  protected readonly erreurChargement = signal(false);
  protected readonly page = signal(0);
  /** Ligne dont une action est en cours (boutons désactivés). */
  protected readonly actionEnCours = signal<string | null>(null);
  /** Ligne dont la suppression attend confirmation. */
  protected readonly aSupprimer = signal<string | null>(null);
  protected readonly erreurLigne = signal<{ id: string; message: string } | null>(null);
  protected readonly message = signal<string | null>(null);

  ngOnInit(): void {
    this.charger();
  }

  protected charger(): void {
    this.erreurChargement.set(false);
    this.service.lister(this.page()).subscribe({
      next: (page) => this.resultat.set(page),
      error: () => this.erreurChargement.set(true),
    });
  }

  protected changerPage(page: number): void {
    this.page.set(page);
    this.charger();
  }

  protected dupliquer(questionnaire: ResumeQuestionnaire): void {
    this.lancer(questionnaire.id);
    this.service.dupliquer(questionnaire.id).subscribe({
      next: (copie) => void this.router.navigate(['/admin/enquetes/questionnaires', copie.id]),
      error: (erreur: HttpErrorResponse) => this.echec(questionnaire.id, erreur, 'La duplication a échoué. Réessayez.'),
    });
  }

  protected supprimer(questionnaire: ResumeQuestionnaire): void {
    this.lancer(questionnaire.id);
    this.service.supprimer(questionnaire.id).subscribe({
      next: () => {
        this.actionEnCours.set(null);
        this.aSupprimer.set(null);
        this.message.set(`Le questionnaire « ${questionnaire.titre} » est supprimé.`);
        this.charger();
      },
      error: (erreur: HttpErrorResponse) => this.echec(questionnaire.id, erreur, 'La suppression a échoué. Réessayez.'),
    });
  }

  private lancer(id: string): void {
    this.actionEnCours.set(id);
    this.erreurLigne.set(null);
    this.message.set(null);
  }

  private echec(id: string, erreur: HttpErrorResponse, secours: string): void {
    this.actionEnCours.set(null);
    this.aSupprimer.set(null);
    this.erreurLigne.set({ id, message: erreur.error?.message ?? secours });
  }
}
