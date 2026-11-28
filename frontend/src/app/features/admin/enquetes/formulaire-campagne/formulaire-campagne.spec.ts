import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';

import { campagneEssai } from '../../../../core/services/enquetes/enquetes.testing';
import { FormulaireCampagne } from './formulaire-campagne';
import { lirePromotions, saisieDepuis, versIso, versLocal } from './saisie-campagne';

const BASE = '/api/admin/enquetes/campagnes';
const QUESTIONNAIRES = {
  contenu: [{ id: 'q1', titre: 'Insertion', description: null, modele: true, verrouille: false, nombreSections: 3,
    nombreQuestions: 9, modifieLe: '2026-11-20T10:00:00Z' }],
  page: 0, taille: 48, totalElements: 1, totalPages: 1,
};

describe('FormulaireCampagne', () => {
  let fixture: ComponentFixture<FormulaireCampagne>;
  let http: HttpTestingController;

  const afficher = async (id: string | null) => {
    TestBed.configureTestingModule({
      imports: [FormulaireCampagne],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap(id ? { id } : {}) } } }],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(FormulaireCampagne);
    fixture.detectChanges();
    http.expectOne((r) => r.url === '/api/admin/enquetes/questionnaires').flush(QUESTIONNAIRES);
    http.expectOne('/api/public/filieres').flush([{ id: 'f1', nom: 'Génie informatique' }]);
    await rafraichir();
    return fixture.nativeElement as HTMLElement;
  };
  const rafraichir = async () => { await fixture.whenStable(); fixture.detectChanges(); };
  const saisir = (racine: HTMLElement, selecteur: string, valeur: string) => {
    const champ = racine.querySelector<HTMLInputElement | HTMLSelectElement>(selecteur)!;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
  };
  const enregistrer = (racine: HTMLElement) =>
    [...racine.querySelectorAll('button')].find((b) => b.textContent?.includes('Enregistrer'))!.click();

  afterEach(() => http.verify());

  it('compte la population ciblée puis crée la campagne', async () => {
    const racine = await afficher(null);
    expect(racine.textContent).toContain('Calcul du nombre de personnes invitées');
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    await vi.waitFor(() => http.expectOne({ method: 'POST', url: `${BASE}/population` }).flush({ nombre: 12 }), { timeout: 2000 });
    await rafraichir();
    expect(racine.textContent).toContain('12 membres actifs correspondent');

    saisir(racine, '#campagne-titre', 'Insertion 2026');
    saisir(racine, '#campagne-questionnaire', 'q1');
    saisir(racine, '#campagne-ouverture', '2026-12-01T09:00');
    saisir(racine, '#campagne-cloture', '2026-12-31T18:00');
    saisir(racine, '#campagne-promotions', '2024, 2023');
    await rafraichir();
    const recapitulatif = racine.querySelector('.recapitulatif')!.textContent!.replace(/\s+/g, ' ');
    expect(recapitulatif).toContain('30 jours');
    expect(recapitulatif).toMatch(/Rappels automatiques.*24 Dec et 29 Dec/);
    enregistrer(racine);
    const creation = await vi.waitFor(() => http.expectOne({ method: 'POST', url: BASE }));
    expect(creation.request.body).toMatchObject({
      titre: 'Insertion 2026', questionnaireId: 'q1', anonyme: false,
      ciblage: { roles: ['ALUMNI'], filiereIds: [], promotions: [2023, 2024], classes: [] },
    });
    creation.flush(campagneEssai({ id: 'nouvelle' }));
    await vi.waitFor(() => expect(navigate).toHaveBeenCalledWith(['/admin/enquetes/campagnes', 'nouvelle'], { replaceUrl: true }));
    http.match(`${BASE}/population`).forEach((r) => r.flush({ nombre: 3 }));
  });

  it('refuse une clôture avant l’ouverture sans rien envoyer', async () => {
    const racine = await afficher(null);
    saisir(racine, '#campagne-titre', 'Test');
    saisir(racine, '#campagne-questionnaire', 'q1');
    saisir(racine, '#campagne-ouverture', '2026-12-10T09:00');
    saisir(racine, '#campagne-cloture', '2026-12-01T09:00');
    await rafraichir();
    enregistrer(racine);
    await rafraichir();
    expect(racine.textContent).toContain('La clôture doit suivre l’ouverture.');
    await vi.waitFor(() => http.match(`${BASE}/population`).forEach((r) => r.flush({ nombre: 1 })), { timeout: 2000 });
    http.expectNone({ method: 'POST', url: BASE });
  });

  it('fige la population et le questionnaire d’une campagne ouverte', async () => {
    const racine = await afficher('c1');
    http.expectOne(`${BASE}/c1`).flush(campagneEssai({ statut: 'OUVERTE' }));
    await rafraichir();
    expect(racine.querySelector<HTMLSelectElement>('#campagne-questionnaire')!.disabled).toBe(true);
    expect(racine.querySelector<HTMLInputElement>('#campagne-ouverture')!.disabled).toBe(true);
    expect(racine.querySelector<HTMLInputElement>('#campagne-cloture')!.disabled).toBe(false);
    expect(racine.textContent).toContain('seuls les textes et la date de clôture');
    await vi.waitFor(() => http.match(`${BASE}/population`).forEach((r) => r.flush({ nombre: 1 })), { timeout: 2000 });
  });
});

describe('saisie d’une campagne', () => {
  it('lit les promotions et refuse une année mal écrite', () => {
    expect(lirePromotions('2024, 2023 2024')).toEqual([2023, 2024]);
    expect(lirePromotions('')).toEqual([]);
    expect(lirePromotions('24')).toBeNull();
  });

  it('convertit les dates entre l’heure locale et le serveur sans décalage', () => {
    const iso = '2026-12-01T09:30:00.000Z';
    expect(versIso(versLocal(iso))).toBe(iso);
    expect(saisieDepuis(campagneEssai()).promotions).toBe('2024');
  });
});
