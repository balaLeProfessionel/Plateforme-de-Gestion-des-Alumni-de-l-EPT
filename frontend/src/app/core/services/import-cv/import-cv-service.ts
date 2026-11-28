import { HttpClient, HttpResponse } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { map } from 'rxjs';
import { DifferencesCv, DisponibiliteImportCv, ImportCv } from '../models/import-cv.model';

// Seul point de contact avec /api/imports-cv. Sans etat : le brouillon en
// cours de relecture est tenu par BrouillonCv.
@Service()
export class ImportCvService {
  private readonly http = inject(HttpClient);

  disponibilite() {
    return this.http.get<DisponibiliteImportCv>('/api/imports-cv/disponibilite');
  }

  deposer(fichiers: readonly File[], consentement: boolean) {
    const donnees = new FormData();
    for (const fichier of fichiers) {
      donnees.append('fichiers', fichier);
    }
    donnees.append('consentement', String(consentement));
    return this.http.post<ImportCv>('/api/imports-cv', donnees);
  }

  consulter(id: string) {
    return this.http.get<ImportCv>(`/api/imports-cv/${id}`);
  }

  /** Brouillon prêt à relire, ou null s'il n'y en a pas (204). */
  courant() {
    return this.http
      .get<ImportCv>('/api/imports-cv/courant', { observe: 'response' })
      .pipe(map((reponse: HttpResponse<ImportCv>) => (reponse.status === 204 ? null : reponse.body)));
  }

  valider(id: string) {
    return this.http.patch<ImportCv>(`/api/imports-cv/${id}/valider`, null);
  }

  /** Écrit le résultat dans le profil, sans écraser ce que le membre a déjà saisi. */
  appliquer(id: string) {
    return this.http.patch<ImportCv>(`/api/imports-cv/${id}/appliquer`, null);
  }

  /** Ce que le CV ajouterait ou changerait dans le profil actuel. */
  differences(id: string) {
    return this.http.get<DifferencesCv>(`/api/imports-cv/${encodeURIComponent(id)}/differences`);
  }

  /** N'écrit que les propositions acceptées (leurs clés) ; les autres sont écartées. */
  appliquerSelection(id: string, cles: readonly string[]) {
    return this.http.patch<ImportCv>(`/api/imports-cv/${encodeURIComponent(id)}/appliquer-selection`, { cles });
  }

  abandonner(id: string) {
    return this.http.patch<ImportCv>(`/api/imports-cv/${id}/abandonner`, null);
  }
}
