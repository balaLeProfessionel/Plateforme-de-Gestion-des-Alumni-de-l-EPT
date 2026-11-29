import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';

import { DoublonOrganismes, OrganismeAdmin, ResultatFusion, ResumeOrganismeAdmin } from '../models/equipe-organisme.model';

const API = '/api/admin/organismes';

/** Organismes vus par l’administration de l’EPT (#215) : comptes représentants, doublons et fusion. */
@Service()
export class AdminOrganismesService {
  private readonly http = inject(HttpClient);

  doublons() {
    return this.http.get<DoublonOrganismes[]>(`${API}/doublons`);
  }

  rechercher(q: string) {
    return this.http.get<ResumeOrganismeAdmin[]>(API, { params: { q } });
  }

  fiche(id: string) {
    return this.http.get<OrganismeAdmin>(`${API}/${encodeURIComponent(id)}`);
  }

  fusionner(gardeId: string, doublonId: string) {
    return this.http.post<ResultatFusion>(`${API}/fusion`, { gardeId, doublonId });
  }
}
