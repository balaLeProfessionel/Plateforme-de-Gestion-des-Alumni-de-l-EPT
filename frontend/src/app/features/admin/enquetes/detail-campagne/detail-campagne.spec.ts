import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';

import { campagneEssai, resultatsEssai } from '../../../../core/services/enquetes/enquetes.testing';
import { Campagne } from '../../../../core/services/models/enquete.model';
import { DetailCampagne } from './detail-campagne';

const URL = '/api/admin/enquetes/campagnes/c1';

describe('DetailCampagne', () => {
  let fixture: ComponentFixture<DetailCampagne>;
  let http: HttpTestingController;

  const afficher = async (campagne: Campagne) => {
    TestBed.configureTestingModule({
      imports: [DetailCampagne],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: 'c1' }) } } }],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DetailCampagne);
    fixture.detectChanges();
    http.expectOne(URL).flush(campagne);
    await rafraichir();
    return fixture.nativeElement as HTMLElement;
  };
  const rafraichir = async () => { await fixture.whenStable(); fixture.detectChanges(); };
  const bouton = (racine: HTMLElement, texte: string) =>
    [...racine.querySelectorAll('button')].find((b) => b.textContent?.includes(texte)) as HTMLButtonElement | undefined;

  afterEach(() => http.verify());

  it('programme un brouillon après confirmation', async () => {
    const racine = await afficher(campagneEssai());
    expect(racine.textContent).toContain('Brouillon');
    expect(bouton(racine, 'Clôturer')).toBeUndefined();
    bouton(racine, 'Programmer')!.click();
    await rafraichir();
    expect(racine.textContent).toContain('Le questionnaire sera verrouillé');
    bouton(racine, 'Confirmer')!.click();
    http.expectOne({ method: 'PATCH', url: `${URL}/programmer` }).flush(campagneEssai({ statut: 'PROGRAMMEE' }));
    await vi.waitFor(() => {
      fixture.detectChanges();
      expect(racine.querySelector('[role="status"]')?.textContent).toContain('Campagne programmée.');
    });
    expect(bouton(racine, 'Repasser en brouillon')).toBeDefined();
  });

  it('affiche les résultats d’une campagne ouverte et relance les non-répondants', async () => {
    const racine = await afficher(campagneEssai({
      statut: 'OUVERTE', nombreInvites: 4, nombreSoumises: 2, nombreEnCours: 1,
      envois: [{ type: 'OUVERTURE', nombreDestinataires: 4, envoyeeLe: '2026-12-01T09:00:00Z' }],
    }));
    http.expectOne(`${URL}/resultats`).flush(resultatsEssai());
    await rafraichir();
    expect(racine.textContent).toContain('Annonce d’ouverture');
    expect(racine.textContent).toContain('50 %');
    expect(racine.textContent).toContain('En emploi');
    expect(racine.querySelector('.tuiles')?.textContent).toMatch(/Moyenne\s*450/);
    expect(racine.querySelector('[aria-current="step"]')?.textContent).toContain('Ouverte');
    expect(racine.querySelectorAll('.jalons .passe').length).toBe(2);
    expect(racine.textContent).toContain('Plus de stages');

    bouton(racine, 'Relancer maintenant')!.click();
    http.expectOne({ method: 'POST', url: `${URL}/relancer` })
      .flush({ message: 'Une relance est déjà partie : attendez 24 heures entre deux relances.' }, { status: 409, statusText: 'Conflict' });
    await vi.waitFor(() => {
      fixture.detectChanges();
      expect(racine.querySelector('[role="alert"]')?.textContent).toContain('24 heures');
    });
  });

  it('supprime une campagne programmée et revient à la liste', async () => {
    const racine = await afficher(campagneEssai({ statut: 'PROGRAMMEE' }));
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    bouton(racine, 'Supprimer')!.click();
    await rafraichir();
    bouton(racine, 'Confirmer')!.click();
    http.expectOne({ method: 'DELETE', url: URL }).flush(null);
    await vi.waitFor(() => expect(navigate).toHaveBeenCalledWith(['/admin/enquetes/campagnes']));
  });

  it('ne propose plus d’action sur une campagne archivée', async () => {
    const racine = await afficher(campagneEssai({ statut: 'ARCHIVEE' }));
    http.expectOne(`${URL}/resultats`).flush(resultatsEssai());
    await rafraichir();
    expect(racine.querySelector('[aria-label="Actions sur la campagne"]')).toBeNull();
  });
});
