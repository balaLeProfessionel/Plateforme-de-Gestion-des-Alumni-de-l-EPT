import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { Enquete, EnqueteARemplir, ValeurReponse } from '../models/enquete.model';

const BASE = '/api/enquetes';

/** Enquêtes auxquelles le membre connecté est invité (#53). */
@Service()
export class EnquetesService {
  private readonly http = inject(HttpClient);

  aRemplir() {
    return this.http.get<EnqueteARemplir[]>(`${BASE}/a-remplir`);
  }

  obtenir(campagneId: string) {
    return this.http.get<Enquete>(`${BASE}/${encodeURIComponent(campagneId)}`);
  }

  enregistrerBrouillon(campagneId: string, reponses: ValeurReponse[]) {
    return this.http.put<Enquete>(`${BASE}/${encodeURIComponent(campagneId)}/brouillon`, { reponses });
  }

  soumettre(campagneId: string, reponses: ValeurReponse[]) {
    return this.http.post<Enquete>(`${BASE}/${encodeURIComponent(campagneId)}/soumettre`, { reponses });
  }
}
