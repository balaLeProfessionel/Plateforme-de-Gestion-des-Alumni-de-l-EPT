import { DatePipe, DOCUMENT } from '@angular/common';
import { afterNextRender, Component, computed, inject, Injector, signal } from '@angular/core';
import { Observable } from 'rxjs';

import {
  EquipeOrganisme as Equipe, InvitationEquipe, LIBELLES_ROLE_ORGANISME, MembreEquipe, RoleOrganisme,
} from '../../../core/services/models/equipe-organisme.model';
import { EquipeOrganismeService } from '../../../core/services/organisme/equipe-organisme';
import { FormulaireInvitation } from './formulaire-invitation';

/** Action irréversible en attente de confirmation, sur la ligne d’un membre, d’une demande ou d’une invitation. */
interface Confirmation { cle: string; libelle: string; action: () => Observable<void>; succes: string }

/**
 * Équipe de l’organisme (#215) : les comptes qui le représentent. Ses administrateurs y invitent des collègues,
 * répondent aux demandes de rattachement, changent les rôles et retirent un membre ; les recruteurs la consultent.
 */
@Component({
  selector: 'app-equipe-organisme',
  imports: [DatePipe, FormulaireInvitation],
  templateUrl: './equipe-organisme.html',
  styleUrls: ['../../admin/formulaire-admin.scss', '../../admin/etats-admin.scss', './equipe-organisme.scss'],
})
export class EquipeOrganisme {
  private readonly equipeService = inject(EquipeOrganismeService);
  private readonly injector = inject(Injector);
  private readonly document = inject(DOCUMENT);

  protected readonly libelles = LIBELLES_ROLE_ORGANISME;
  protected readonly roles: readonly RoleOrganisme[] = ['ADMINISTRATEUR', 'RECRUTEUR'];
  protected readonly equipe = signal<Equipe | null>(null);
  protected readonly erreurChargement = signal(false);
  /** Rôle choisi pour chaque demande avant de l’accepter ; recruteur par défaut. */
  protected readonly rolesDemandes = signal<Readonly<Record<string, RoleOrganisme>>>({});
  protected readonly enCours = signal<string | null>(null);
  protected readonly aConfirmer = signal<Confirmation | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly erreur = signal<string | null>(null);
  protected readonly administrateur = computed(() => this.equipe()?.monRole === 'ADMINISTRATEUR');
  /** Le dernier administrateur actif ne peut ni partir ni devenir recruteur : l’organisme garderait une équipe sans gestionnaire. */
  protected readonly administrateursActifs = computed(() =>
    this.equipe()?.membres.filter((m) => m.role === 'ADMINISTRATEUR' && m.statut === 'ACTIF').length ?? 0);

  constructor() {
    this.charger();
  }

  protected charger(): void {
    this.erreurChargement.set(false);
    this.equipeService.equipe().subscribe({
      next: (equipe) => this.equipe.set(equipe),
      error: () => this.erreurChargement.set(true),
    });
  }

  protected nomComplet(personne: { prenom: string | null; nom: string }): string {
    return [personne.prenom, personne.nom].filter(Boolean).join(' ');
  }

  protected dernierAdministrateur(membre: MembreEquipe): boolean {
    return membre.role === 'ADMINISTRATEUR' && this.administrateursActifs() <= 1;
  }

  protected changerRole(membre: MembreEquipe, evenement: Event): void {
    const role = (evenement.target as HTMLSelectElement).value as RoleOrganisme;
    if (role === membre.role) return;
    this.executer(`role-${membre.id}`, this.equipeService.changerRole(membre.id, role),
      `${this.nomComplet(membre)} est maintenant ${this.libelles[role].toLowerCase()}.`);
  }

  protected choisirRoleDemande(id: string, evenement: Event): void {
    const role = (evenement.target as HTMLSelectElement).value as RoleOrganisme;
    this.rolesDemandes.update((roles) => ({ ...roles, [id]: role }));
  }

  protected accepter(id: string, nom: string): void {
    this.executer(`accepter-${id}`, this.equipeService.accepter(id, this.rolesDemandes()[id] ?? 'RECRUTEUR'), `${nom} a rejoint l’équipe.`);
  }

  protected demanderConfirmation(confirmation: Confirmation): void {
    this.aConfirmer.set(confirmation);
    this.focaliser(`confirmer-${confirmation.cle}`);
  }

  protected annulerConfirmation(): void {
    const cle = this.aConfirmer()?.cle;
    this.aConfirmer.set(null);
    if (cle) this.focaliser(`action-${cle}`);
  }

  protected confirmer(): void {
    const confirmation = this.aConfirmer();
    if (!confirmation) return;
    this.aConfirmer.set(null);
    this.executer(confirmation.cle, confirmation.action(), confirmation.succes, true);
  }

  protected retirer(membre: MembreEquipe): void {
    this.demanderConfirmation({
      cle: `retirer-${membre.id}`, libelle: `Retirer ${this.nomComplet(membre)}`,
      action: () => this.equipeService.retirer(membre.id),
      succes: `${this.nomComplet(membre)} a été retiré de l’équipe ; ses offres restent à l’organisme.`,
    });
  }

  protected refuser(id: string, nom: string): void {
    this.demanderConfirmation({
      cle: `refuser-${id}`, libelle: `Refuser la demande de ${nom}`,
      action: () => this.equipeService.refuser(id), succes: `La demande de ${nom} a été refusée.`,
    });
  }

  protected annulerInvitation(invitation: InvitationEquipe): void {
    this.demanderConfirmation({
      cle: `invitation-${invitation.id}`, libelle: `Annuler l’invitation de ${invitation.email}`,
      action: () => this.equipeService.annulerInvitation(invitation.id),
      succes: `L’invitation de ${invitation.email} a été annulée.`,
    });
  }

  protected inviteeAjoutee(invitation: InvitationEquipe): void {
    this.equipe.update((equipe) => equipe
      ? { ...equipe, invitations: [...equipe.invitations.filter((i) => i.email !== invitation.email), invitation] }
      : equipe);
  }

  /**
   * `focaliserResultat` : après une action confirmée, la ligne et son bouton disparaissent ; le focus va au message
   * de résultat plutôt que de retomber en haut de la page.
   */
  private executer(cle: string, requete: Observable<void>, succes: string, focaliserResultat = false): void {
    this.enCours.set(cle);
    this.message.set(null);
    this.erreur.set(null);
    requete.subscribe({
      next: () => {
        this.enCours.set(null);
        this.message.set(succes);
        this.charger();
        if (focaliserResultat) this.focaliser('resultat-equipe');
      },
      error: (e: unknown) => {
        this.enCours.set(null);
        const corps = (e as { error?: { message?: unknown } } | null)?.error;
        this.erreur.set(typeof corps?.message === 'string' ? corps.message : 'L’action n’a pas abouti. Réessayez.');
        this.charger();
        if (focaliserResultat) this.focaliser('resultat-equipe');
      },
    });
  }

  private focaliser(id: string): void {
    afterNextRender(() => this.document.getElementById(id)?.focus(), { injector: this.injector });
  }
}
