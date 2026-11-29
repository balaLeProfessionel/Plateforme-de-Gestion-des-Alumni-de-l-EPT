import { Component, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

import { Rattachement } from '../../../core/services/models/equipe-organisme.model';
import { AuthService } from '../../../core/services/auth/auth-service';
import { EquipeOrganismeService } from '../../../core/services/organisme/equipe-organisme';

/**
 * Compte organisme dont la demande pour rejoindre un organisme déjà inscrit attend une réponse (#215) : ses
 * administrateurs, ou l’administration de l’EPT, l’acceptent ou la refusent. Rien de privé n’y est montré.
 */
@Component({
  selector: 'app-attente-rattachement',
  imports: [RouterLink],
  templateUrl: './attente-rattachement.html',
  styleUrl: './attente-rattachement.scss',
})
export class AttenteRattachement {
  private readonly equipeService = inject(EquipeOrganismeService);
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly rattachement = signal<Rattachement | null>(null);
  protected readonly erreur = signal(false);

  constructor() {
    this.charger();
  }

  protected charger(): void {
    this.erreur.set(false);
    this.equipeService.rattachement().subscribe({
      next: (rattachement) => this.rattachement.set(rattachement),
      error: () => this.erreur.set(true),
    });
  }

  protected seDeconnecter(): void {
    this.authService.logout();
    void this.router.navigate(['/connexion']);
  }
}
