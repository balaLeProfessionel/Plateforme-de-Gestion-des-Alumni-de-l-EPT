import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { Questionnaire, QuestionnaireRequest, ResumeQuestionnaire } from '../models/enquete.model';
import { Page } from '../models/mentorat.model';

const BASE = '/api/admin/enquetes/questionnaires';

/** Bibliothèque des questionnaires d’enquête (#52, permission GERER_ENQUETES). */
@Service()
export class QuestionnairesService {
  private readonly http = inject(HttpClient);

  lister(page: number, taille?: number) {
    let params = new HttpParams().set('page', page);
    if (taille) params = params.set('taille', taille);
    return this.http.get<Page<ResumeQuestionnaire>>(BASE, { params });
  }

  obtenir(id: string) {
    return this.http.get<Questionnaire>(`${BASE}/${encodeURIComponent(id)}`);
  }

  creer(requete: QuestionnaireRequest) {
    return this.http.post<Questionnaire>(BASE, requete);
  }

  modifier(id: string, requete: QuestionnaireRequest) {
    return this.http.put<Questionnaire>(`${BASE}/${encodeURIComponent(id)}`, requete);
  }

  dupliquer(id: string) {
    return this.http.post<Questionnaire>(`${BASE}/${encodeURIComponent(id)}/dupliquer`, null);
  }

  supprimer(id: string) {
    return this.http.delete<void>(`${BASE}/${encodeURIComponent(id)}`);
  }
}
