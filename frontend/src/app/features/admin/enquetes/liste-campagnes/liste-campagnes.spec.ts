import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { ResumeCampagne } from '../../../../core/services/models/enquete.model';
import { ListeCampagnes } from './liste-campagnes';

const BASE = '/api/admin/enquetes/campagnes';
const resume = (id: string, autres: Partial<ResumeCampagne> = {}): ResumeCampagne => ({
  id, titre: `Campagne ${id}`, questionnaire: 'Insertion', statut: 'OUVERTE', dateOuverture: '2026-12-01T09:00:00Z',
  dateCloture: '2026-12-31T18:00:00Z', anonyme: false, nombreInvites: 8, nombreSoumises: 2, ...autres,
});
const page = (contenu: ResumeCampagne[]) => ({ contenu, page: 0, taille: 20, totalElements: contenu.length, totalPages: 1 });

describe('ListeCampagnes', () => {
  let fixture: ComponentFixture<ListeCampagnes>;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [ListeCampagnes],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ListeCampagnes);
    fixture.detectChanges();
  });
  afterEach(() => http.verify());

  const rafraichir = async () => { await fixture.whenStable(); fixture.detectChanges(); };

  it('affiche le statut et le taux de réponse des campagnes en cours', async () => {
    http.expectOne((r) => r.url === BASE && r.params.get('archivees') === 'false')
      .flush(page([resume('a', { anonyme: true }), resume('b', { statut: 'BROUILLON', nombreInvites: 0, nombreSoumises: 0 })]));
    await rafraichir();
    const cartes = [...(fixture.nativeElement as HTMLElement).querySelectorAll('.ligne-carte')];
    expect(cartes[0].textContent).toContain('Ouverte');
    expect(cartes[0].textContent).toContain('Anonyme');
    expect(cartes[0].textContent).toContain('2 réponses sur 8 invités (25 %)');
    expect(cartes[1].textContent).toContain('Brouillon');
    expect(cartes[1].textContent).not.toContain('réponse');
  });

  it('bascule sur les campagnes archivées', async () => {
    http.expectOne((r) => r.url === BASE).flush(page([]));
    await rafraichir();
    const racine = fixture.nativeElement as HTMLElement;
    [...racine.querySelectorAll('button')].find((b) => b.textContent?.includes('Archivées'))!.click();
    http.expectOne((r) => r.url === BASE && r.params.get('archivees') === 'true').flush(page([]));
    await rafraichir();
    expect(racine.textContent).toContain('Aucune campagne archivée');
    expect(racine.querySelector('[aria-pressed="true"]')?.textContent).toContain('Archivées');
  });
});
