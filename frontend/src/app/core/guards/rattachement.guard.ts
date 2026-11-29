import { inject } from '@angular/core';
import { CanActivateChildFn, Router } from '@angular/router';
import { map, of } from 'rxjs';

import { AuthService } from '../services/auth/auth-service';
import { EquipeOrganismeService } from '../services/organisme/equipe-organisme';

/**
 * Un compte organisme dont la demande pour rejoindre un organisme attend encore (#215) n’entre pas dans l’espace
 * membre : il attend sur sa page. Une erreur réseau laisse passer, le serveur refusant de toute façon le privé.
 */
export const rattachementOrganismeGuard: CanActivateChildFn = () => {
  const utilisateur = inject(AuthService).utilisateur();
  if (utilisateur?.role !== 'ORGANISME') return of(true);
  const router = inject(Router);
  return inject(EquipeOrganismeService).estRattache(utilisateur.id)
    .pipe(map((rattache) => rattache || router.createUrlTree(['/organisme/attente'])));
};
