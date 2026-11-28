import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { afterNextRender, Component, computed, ElementRef, inject, Injector, signal, viewChild } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { CampagnesService } from '../../../../core/services/enquetes/campagnes';
import { LIBELLES_CLASSE } from '../../../../core/services/models/classe.model';
import {
  Campagne, LIBELLES_STATUT_CAMPAGNE, LIBELLES_TYPE_RELANCE, ROLES_CIBLABLES, StatutCampagne, tauxReponse,
} from '../../../../core/services/models/enquete.model';
import { PageAdmin } from '../../page-admin/page-admin';
import { ResultatsCampagneComponent } from '../resultats-campagne/resultats-campagne';

/** Étapes du cycle de vie, dans l’ordre. */
const CYCLE: StatutCampagne[] = ['BROUILLON', 'PROGRAMMEE', 'OUVERTE', 'CLOTUREE', 'ARCHIVEE'];

interface Jalon { statut: StatutCampagne; libelle: string; etat: 'passe' | 'courant' | 'futur'; date: string | null }

type Action = 'programmer' | 'brouillon' | 'cloturer' | 'archiver' | 'relancer' | 'supprimer';

/** Actions qui demandent une confirmation en ligne, avec leur message. */
const CONFIRMATIONS: Partial<Record<Action, string>> = {
  programmer: 'Le questionnaire sera verrouillé. Si la date d’ouverture est passée, la campagne s’ouvre et les invitations partent tout de suite.',
  cloturer: 'Les réponses ne seront plus acceptées. Cette action est définitive.',
  supprimer: 'La campagne sera supprimée définitivement.',
};

/** Page d’une campagne (#51, #54, #55) : résumé, actions selon le statut, envois et résultats. */
@Component({
  selector: 'app-detail-campagne',
  imports: [DatePipe, RouterLink, PageAdmin, ResultatsCampagneComponent],
  templateUrl: './detail-campagne.html',
  styleUrls: ['../../formulaire-admin.scss', '../../etats-admin.scss', '../enquetes-admin.scss', './detail-campagne.scss'],
})
export class DetailCampagne {
  private readonly service = inject(CampagnesService);
  private readonly router = inject(Router);
  private readonly injector = inject(Injector);
  private readonly zoneMessage = viewChild<ElementRef<HTMLElement>>('zoneMessage');

  protected readonly parents = [{ libelle: 'Campagnes', lien: '/admin/enquetes/campagnes' }];
  protected readonly libellesStatut = LIBELLES_STATUT_CAMPAGNE;
  protected readonly libellesEnvoi = LIBELLES_TYPE_RELANCE;
  protected readonly confirmations = CONFIRMATIONS;
  protected readonly id = inject(ActivatedRoute).snapshot.paramMap.get('id') ?? '';
  protected readonly campagne = signal<Campagne | null>(null);
  protected readonly erreurChargement = signal<string | null>(null);
  protected readonly enCours = signal(false);
  protected readonly aConfirmer = signal<Action | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly erreur = signal<string | null>(null);

  protected readonly publics = computed(() => {
    const c = this.campagne();
    if (!c) return '';
    return ROLES_CIBLABLES.filter((r) => c.ciblage.roles.includes(r.role)).map((r) => r.libelle).join(', ');
  });
  protected readonly classes = computed(() => (this.campagne()?.ciblage.classes ?? []).map((c) => LIBELLES_CLASSE[c]).join(', '));
  protected readonly filieres = computed(() => (this.campagne()?.ciblage.filieres ?? []).map((f) => f.nom).join(', '));
  protected readonly taux = tauxReponse;
  /** Jalons Brouillon → Archivée : date réelle si l’étape est franchie, date prévue pour l’ouverture et la clôture. */
  protected readonly jalons = computed<Jalon[]>(() => {
    const c = this.campagne();
    if (!c) return [];
    const courant = CYCLE.indexOf(c.statut);
    const dates: Record<StatutCampagne, string | null> = {
      BROUILLON: c.creeLe, PROGRAMMEE: null, OUVERTE: c.ouverteLe ?? c.dateOuverture,
      CLOTUREE: c.clotureeLe ?? c.dateCloture, ARCHIVEE: c.archiveeLe,
    };
    return CYCLE.map((statut, i) => ({
      statut, libelle: LIBELLES_STATUT_CAMPAGNE[statut], date: dates[statut],
      etat: i < courant ? 'passe' : i === courant ? 'courant' : 'futur',
    }));
  });
  /** Jours avant la clôture prévue (arrondi au-dessus, jamais négatif). */
  protected readonly joursRestants = computed(() => {
    const c = this.campagne();
    return c ? Math.max(0, Math.ceil((Date.parse(c.dateCloture) - Date.now()) / 86_400_000)) : 0;
  });
  protected readonly avecResultats = computed(() => ['OUVERTE', 'CLOTUREE', 'ARCHIVEE'].includes(this.campagne()?.statut ?? ''));

  constructor() {
    this.service.obtenir(this.id).subscribe({
      next: (campagne) => this.campagne.set(campagne),
      error: (erreur: HttpErrorResponse) => this.erreurChargement.set(erreur.status === 404
        ? 'Cette campagne est introuvable.' : 'Impossible de charger la campagne.'),
    });
  }

  protected demander(action: Action): void {
    this.erreur.set(null);
    if (CONFIRMATIONS[action]) this.aConfirmer.set(action);
    else void this.executer(action);
  }

  protected async executer(action: Action): Promise<void> {
    this.aConfirmer.set(null);
    this.message.set(null);
    this.erreur.set(null);
    this.enCours.set(true);
    try {
      if (action === 'supprimer') {
        await firstValueFrom(this.service.supprimer(this.id));
        await this.router.navigate(['/admin/enquetes/campagnes']);
        return;
      }
      if (action === 'relancer') {
        const { nombreDestinataires } = await firstValueFrom(this.service.relancer(this.id));
        this.annoncer(`Relance envoyée à ${nombreDestinataires} personne${nombreDestinataires > 1 ? 's' : ''}.`);
        this.campagne.set(await firstValueFrom(this.service.obtenir(this.id)));
        return;
      }
      const campagne = await firstValueFrom(this.service.changerStatut(this.id, action));
      this.campagne.set(campagne);
      this.annoncer(`Campagne ${LIBELLES_STATUT_CAMPAGNE[campagne.statut].toLowerCase()}.`);
    } catch (erreur) {
      this.erreur.set(erreur instanceof HttpErrorResponse && erreur.error?.message
        ? erreur.error.message : 'L’action a échoué. Réessayez.');
    } finally {
      this.enCours.set(false);
    }
  }

  private annoncer(texte: string): void {
    this.message.set(texte);
    afterNextRender(() => this.zoneMessage()?.nativeElement.focus(), { injector: this.injector });
  }
}
