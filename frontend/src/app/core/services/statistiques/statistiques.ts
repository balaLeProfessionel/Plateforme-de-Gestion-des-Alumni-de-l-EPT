import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { CriteresStatistiques, SituationMembre, StatistiquesInsertion } from '../models/statistiques.model';

/** Un graphique de la page pour le rapport PDF. */
export interface GraphiqueExporte { titre: string; image: string }

function parametres(criteres: CriteresStatistiques): HttpParams {
  let params = new HttpParams();
  if (criteres.filiere) params = params.set('filiere', criteres.filiere);
  if (criteres.promotion) params = params.set('promotion', criteres.promotion);
  if (criteres.diplome) params = params.set('diplome', criteres.diplome);
  return params;
}

/** Statistiques d’insertion : administration et enseignants ; le serveur fixe le périmètre selon le lecteur. */
@Service()
export class StatistiquesService {
  private readonly http = inject(HttpClient);

  insertion(criteres: CriteresStatistiques) {
    return this.http.get<StatistiquesInsertion>('/api/statistiques/insertion', { params: parametres(criteres) });
  }

  /** Classeur Excel pour ces filtres (administration) ; la réponse porte le nom du fichier. */
  exporterExcel(criteres: CriteresStatistiques) {
    return this.http.get('/api/statistiques/insertion/export.xlsx', { params: parametres(criteres), responseType: 'blob', observe: 'response' });
  }

  /** Rapport PDF : les filtres et les graphiques dessinés à l’écran (PNG en base64). */
  exporterPdf(criteres: CriteresStatistiques, graphiques: readonly GraphiqueExporte[]) {
    return this.http.post('/api/statistiques/insertion/export.pdf', { ...criteres, graphiques },
      { responseType: 'blob', observe: 'response' });
  }

  /** Encart « Où en êtes-vous ? » : situation du membre connecté, déclaration en un clic, report de 30 jours. */
  maSituation() {
    return this.http.get<SituationMembre>('/api/profil/me/situation');
  }

  declarerSituation(situation: string) {
    return this.http.put<SituationMembre>('/api/profil/me/situation', { situation });
  }

  reporterSituation() {
    return this.http.post<SituationMembre>('/api/profil/me/situation/report', {});
  }
}
