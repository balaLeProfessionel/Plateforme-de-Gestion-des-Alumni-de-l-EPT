import { Component, inject, output, signal } from '@angular/core';
import { email, form, FormField, required, submit } from '@angular/forms/signals';
import { firstValueFrom } from 'rxjs';

import { InvitationEquipe, LIBELLES_ROLE_ORGANISME, RoleOrganisme } from '../../../core/services/models/equipe-organisme.model';
import { EquipeOrganismeService } from '../../../core/services/organisme/equipe-organisme';

/** Invitation d’un collègue par e-mail, avec le rôle qu’il aura dans l’équipe (#215). */
@Component({
  selector: 'app-formulaire-invitation',
  imports: [FormField],
  templateUrl: './formulaire-invitation.html',
  styleUrl: '../../admin/formulaire-admin.scss',
})
export class FormulaireInvitation {
  private readonly equipeService = inject(EquipeOrganismeService);

  readonly invitee = output<InvitationEquipe>();

  protected readonly roles: readonly RoleOrganisme[] = ['RECRUTEUR', 'ADMINISTRATEUR'];
  protected readonly libelles = LIBELLES_ROLE_ORGANISME;
  protected readonly modele = signal<{ email: string; role: RoleOrganisme }>({ email: '', role: 'RECRUTEUR' });
  protected readonly formulaire = form(this.modele, (champ) => {
    required(champ.email, { message: 'Indiquez l’adresse e-mail de votre collègue.' });
    email(champ.email, { message: 'Cette adresse e-mail n’est pas valide.' });
  });
  protected readonly envoi = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly confirmation = signal<string | null>(null);

  protected enErreur(): boolean {
    return this.formulaire.email().touched() && this.formulaire.email().invalid();
  }

  protected async inviter(evenement: Event): Promise<void> {
    evenement.preventDefault();
    this.erreur.set(null);
    this.confirmation.set(null);
    let invitation: InvitationEquipe | null = null;
    await submit(this.formulaire, async () => {
      this.envoi.set(true);
      const { email: adresse, role } = this.modele();
      try {
        invitation = await firstValueFrom(this.equipeService.inviter(adresse.trim(), role));
      } catch (e: unknown) {
        this.erreur.set(messageDe(e) ?? 'L’invitation n’a pas pu être envoyée.');
      } finally {
        this.envoi.set(false);
      }
      return undefined;
    });
    // Vidé une fois submit() terminé : pendant l’envoi, il marque les champs touchés et le champ vide passerait en erreur.
    if (invitation) this.reussite(invitation);
  }

  private reussite(invitation: InvitationEquipe): void {
    this.confirmation.set(`Invitation envoyée à ${invitation.email}.`);
    this.modele.set({ email: '', role: 'RECRUTEUR' });
    this.formulaire().reset();
    this.invitee.emit(invitation);
  }
}

function messageDe(e: unknown): string | null {
  const corps = (e as { error?: { message?: unknown } } | null)?.error;
  return typeof corps?.message === 'string' ? corps.message : null;
}
