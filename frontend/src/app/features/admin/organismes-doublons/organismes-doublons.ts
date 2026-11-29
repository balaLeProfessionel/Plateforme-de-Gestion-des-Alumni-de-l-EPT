import { DOCUMENT } from '@angular/common';
import { afterNextRender, Component, computed, DestroyRef, inject, Injector, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { DoublonOrganismes, ResultatFusion, ResumeOrganismeAdmin } from '../../../core/services/models/equipe-organisme.model';
import { AdminOrganismesService } from '../../../core/services/organisme/admin-organismes';
import { PageAdmin } from '../page-admin/page-admin';

const DELAI_RECHERCHE_MS = 300;
const STATUTS: Record<ResumeOrganismeAdmin['statut'], string> = { ACTIF: 'Actif', EN_ATTENTE: 'En attente', SUSPENDU: 'Suspendu' };

/** Fusion demandée : le profil gardé reçoit tout ce qui dépend de l’autre, supprimé ensuite. */
interface Fusion { garde: ResumeOrganismeAdmin; doublon: ResumeOrganismeAdmin }

/**
 * Organismes inscrits deux fois (#215) : l’administration choisit le profil à garder. Comptes, offres, conventions et
 * le reste y sont rattachés, ses champs vides complétés par l’autre profil, qui est supprimé ; la fusion est journalisée.
 */
@Component({
  selector: 'app-organismes-doublons',
  imports: [PageAdmin, RouterLink],
  templateUrl: './organismes-doublons.html',
  styleUrls: ['../formulaire-admin.scss', '../etats-admin.scss', './organismes-doublons.scss'],
})
export class OrganismesDoublons {
  private readonly service = inject(AdminOrganismesService);
  private readonly injector = inject(Injector);
  private readonly document = inject(DOCUMENT);
  private minuteur: ReturnType<typeof setTimeout> | undefined;

  protected readonly statuts = STATUTS;
  protected readonly doublons = signal<readonly DoublonOrganismes[] | null>(null);
  protected readonly erreurChargement = signal(false);
  protected readonly recherche = signal('');
  protected readonly resultats = signal<readonly ResumeOrganismeAdmin[]>([]);
  protected readonly garde = signal<ResumeOrganismeAdmin | null>(null);
  protected readonly doublon = signal<ResumeOrganismeAdmin | null>(null);
  protected readonly aConfirmer = signal<Fusion | null>(null);
  protected readonly enCours = signal(false);
  protected readonly resultat = signal<ResultatFusion | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly fusionManuelle = computed<Fusion | null>(() => {
    const garde = this.garde();
    const doublon = this.doublon();
    return garde && doublon && garde.id !== doublon.id ? { garde, doublon } : null;
  });
  protected readonly rattaches = computed(() => Object.entries(this.resultat()?.rattaches ?? {})
    .filter(([, nombre]) => nombre > 0)
    .map(([libelle, nombre]) => `${libelle} : ${nombre}`));

  constructor() {
    inject(DestroyRef).onDestroy(() => clearTimeout(this.minuteur));
    this.charger();
  }

  protected charger(): void {
    this.erreurChargement.set(false);
    this.service.doublons().subscribe({
      next: (doublons) => this.doublons.set(doublons),
      error: () => this.erreurChargement.set(true),
    });
  }

  protected rechercher(evenement: Event): void {
    const texte = (evenement.target as HTMLInputElement).value;
    this.recherche.set(texte);
    clearTimeout(this.minuteur);
    if (texte.trim().length < 2) {
      this.resultats.set([]);
      return;
    }
    this.minuteur = setTimeout(() => this.service.rechercher(texte.trim()).subscribe({
      next: (liste) => this.resultats.set(liste),
      error: () => this.resultats.set([]),
    }), DELAI_RECHERCHE_MS);
  }

  protected choisirGarde(organisme: ResumeOrganismeAdmin): void {
    this.garde.set(organisme);
    if (this.doublon()?.id === organisme.id) this.doublon.set(null);
  }

  protected choisirDoublon(organisme: ResumeOrganismeAdmin): void {
    this.doublon.set(organisme);
    if (this.garde()?.id === organisme.id) this.garde.set(null);
  }

  protected demander(fusion: Fusion): void {
    this.aConfirmer.set(fusion);
    this.erreur.set(null);
    this.focaliser('confirmation-fusion');
  }

  protected annuler(): void {
    this.aConfirmer.set(null);
  }

  protected fusionner(): void {
    const fusion = this.aConfirmer();
    if (!fusion) return;
    this.enCours.set(true);
    this.erreur.set(null);
    this.service.fusionner(fusion.garde.id, fusion.doublon.id).subscribe({
      next: (resultat) => {
        this.enCours.set(false);
        this.aConfirmer.set(null);
        this.resultat.set(resultat);
        this.garde.set(null);
        this.doublon.set(null);
        this.resultats.update((liste) => liste.filter((o) => o.id !== fusion.doublon.id));
        this.charger();
        this.focaliser('resultat-fusion');
      },
      error: (e: unknown) => {
        this.enCours.set(false);
        const corps = (e as { error?: { message?: unknown } } | null)?.error;
        this.erreur.set(typeof corps?.message === 'string' ? corps.message : 'La fusion n’a pas abouti. Réessayez.');
      },
    });
  }

  private focaliser(id: string): void {
    afterNextRender(() => this.document.getElementById(id)?.focus(), { injector: this.injector });
  }
}
