import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CampagnesService } from '../../../../core/services/enquetes/campagnes';
import { LIBELLES_STATUT_CAMPAGNE, ResumeCampagne, tauxReponse } from '../../../../core/services/models/enquete.model';
import { Page } from '../../../../core/services/models/mentorat.model';
import { PageAdmin } from '../../page-admin/page-admin';
import { PaginationAdmin } from '../../pagination-admin/pagination-admin';

/** Campagnes d’enquête (#51) : en cours (brouillon → clôturée) ou archivées, les plus récentes d’abord. */
@Component({
  selector: 'app-liste-campagnes',
  imports: [DatePipe, RouterLink, PageAdmin, PaginationAdmin],
  templateUrl: './liste-campagnes.html',
  styleUrls: ['../../formulaire-admin.scss', '../../etats-admin.scss', '../enquetes-admin.scss', './liste-campagnes.scss'],
})
export class ListeCampagnes implements OnInit {
  private readonly service = inject(CampagnesService);

  protected readonly libelles = LIBELLES_STATUT_CAMPAGNE;
  protected readonly taux = tauxReponse;
  protected readonly archivees = signal(false);
  protected readonly page = signal(0);
  protected readonly resultat = signal<Page<ResumeCampagne> | null>(null);
  protected readonly erreurChargement = signal(false);

  ngOnInit(): void {
    this.charger();
  }

  protected afficher(archivees: boolean): void {
    if (archivees === this.archivees()) return;
    this.archivees.set(archivees);
    this.page.set(0);
    this.resultat.set(null);
    this.charger();
  }

  protected changerPage(page: number): void {
    this.page.set(page);
    this.charger();
  }

  protected charger(): void {
    this.erreurChargement.set(false);
    this.service.lister(this.archivees(), this.page()).subscribe({
      next: (page) => this.resultat.set(page),
      error: () => this.erreurChargement.set(true),
    });
  }
}
