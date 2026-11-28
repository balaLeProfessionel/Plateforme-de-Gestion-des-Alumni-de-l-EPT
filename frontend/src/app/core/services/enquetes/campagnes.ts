import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { Campagne, CampagneRequest, CiblageRequest, ResultatsCampagne, ResumeCampagne } from '../models/enquete.model';
import { Page } from '../models/mentorat.model';

const BASE = '/api/admin/enquetes/campagnes';

/** Campagnes d’enquête (#51, #54, #55 ; permission GERER_ENQUETES). */
@Service()
export class CampagnesService {
  private readonly http = inject(HttpClient);

  lister(archivees: boolean, page: number) {
    return this.http.get<Page<ResumeCampagne>>(BASE, { params: new HttpParams().set('archivees', archivees).set('page', page) });
  }

  obtenir(id: string) {
    return this.http.get<Campagne>(this.url(id));
  }

  compterPopulation(ciblage: CiblageRequest) {
    return this.http.post<{ nombre: number }>(`${BASE}/population`, ciblage);
  }

  creer(requete: CampagneRequest) {
    return this.http.post<Campagne>(BASE, requete);
  }

  modifier(id: string, requete: CampagneRequest) {
    return this.http.put<Campagne>(this.url(id), requete);
  }

  /** programmer, brouillon, cloturer ou archiver. */
  changerStatut(id: string, action: 'programmer' | 'brouillon' | 'cloturer' | 'archiver') {
    return this.http.patch<Campagne>(`${this.url(id)}/${action}`, null);
  }

  relancer(id: string) {
    return this.http.post<{ nombreDestinataires: number }>(`${this.url(id)}/relancer`, null);
  }

  supprimer(id: string) {
    return this.http.delete<void>(this.url(id));
  }

  resultats(id: string) {
    return this.http.get<ResultatsCampagne>(`${this.url(id)}/resultats`);
  }

  exporter(id: string) {
    return this.http.get(`${this.url(id)}/export`, { responseType: 'blob' });
  }

  private url(id: string): string {
    return `${BASE}/${encodeURIComponent(id)}`;
  }
}
