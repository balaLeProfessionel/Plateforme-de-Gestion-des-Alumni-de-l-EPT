import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { catchError, map, of, tap } from 'rxjs';

import {
  ApercuInvitation, EquipeOrganisme, InvitationEquipe, Rattachement, RoleOrganisme,
} from '../models/equipe-organisme.model';
import { OrganismeSuggestion } from '../models/organisme.model';

const API = '/api/organisme';

/** Équipe d’un organisme (#215) : plusieurs comptes le représentent, ses administrateurs la gèrent. */
@Service()
export class EquipeOrganismeService {
  private readonly http = inject(HttpClient);

  /** Dernier compte vu rattaché à son organisme : l’espace membre ne revérifie pas à chaque navigation. */
  private compteRattache: string | null = null;

  rattachement() {
    return this.http.get<Rattachement>(`${API}/me/rattachement`);
  }

  /** Rattachement du compte connecté, retenu une fois acquis (une demande en attente est revérifiée). */
  estRattache(compteId: string) {
    if (this.compteRattache === compteId) return of(true);
    return this.rattachement().pipe(
      map((r) => r.etat !== 'DEMANDE_EN_ATTENTE'),
      tap((rattache) => this.compteRattache = rattache ? compteId : null),
      catchError(() => of(true)),
    );
  }

  equipe() {
    return this.http.get<EquipeOrganisme>(`${API}/equipe`);
  }

  inviter(email: string, role: RoleOrganisme) {
    return this.http.post<InvitationEquipe>(`${API}/equipe/invitations`, { email, role });
  }

  annulerInvitation(id: string) {
    return this.http.delete<void>(`${API}/equipe/invitations/${encodeURIComponent(id)}`);
  }

  accepter(id: string, role: RoleOrganisme) {
    return this.http.patch<void>(`${API}/equipe/demandes/${encodeURIComponent(id)}/accepter`, { role });
  }

  refuser(id: string) {
    return this.http.patch<void>(`${API}/equipe/demandes/${encodeURIComponent(id)}/refuser`, {});
  }

  changerRole(id: string, role: RoleOrganisme) {
    return this.http.patch<void>(`${API}/equipe/membres/${encodeURIComponent(id)}/role`, { role });
  }

  retirer(id: string) {
    return this.http.patch<void>(`${API}/equipe/membres/${encodeURIComponent(id)}/retirer`, {});
  }

  /** Page d’inscription, sans connexion : l’invitation reçue par e-mail. */
  apercuInvitation(jeton: string) {
    return this.http.get<ApercuInvitation>(`/api/auth/invitations-organisme/${encodeURIComponent(jeton)}`);
  }

  /** Page d’inscription, sans connexion : organismes existants à rejoindre (nom seulement). */
  organismesARejoindre(q: string) {
    return this.http.get<OrganismeSuggestion[]>('/api/auth/organismes', { params: { q } });
  }
}
