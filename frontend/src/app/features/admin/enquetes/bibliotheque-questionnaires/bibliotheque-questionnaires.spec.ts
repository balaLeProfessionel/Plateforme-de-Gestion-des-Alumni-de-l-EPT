import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';

import { ResumeQuestionnaire } from '../../../../core/services/models/enquete.model';
import { Page } from '../../../../core/services/models/mentorat.model';
import { BibliothequeQuestionnaires } from './bibliotheque-questionnaires';

const BASE = '/api/admin/enquetes/questionnaires';
const resume = (id: string, titre: string, autres: Partial<ResumeQuestionnaire> = {}): ResumeQuestionnaire => ({
  id, titre, description: null, modele: false, verrouille: false, nombreSections: 2, nombreQuestions: 5,
  modifieLe: '2026-11-20T10:00:00Z', ...autres,
});
const page = (contenu: ResumeQuestionnaire[]): Page<ResumeQuestionnaire> =>
  ({ contenu, page: 0, taille: 20, totalElements: contenu.length, totalPages: 1 });

describe('BibliothequeQuestionnaires', () => {
  let fixture: ComponentFixture<BibliothequeQuestionnaires>;
  let http: HttpTestingController;

  const afficher = async (liste: ResumeQuestionnaire[]) => {
    TestBed.configureTestingModule({
      imports: [BibliothequeQuestionnaires],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(BibliothequeQuestionnaires);
    fixture.detectChanges();
    http.expectOne((r) => r.url === BASE && r.params.get('page') === '0').flush(page(liste));
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  };
  const carte = (racine: HTMLElement, titre: string) => [...racine.querySelectorAll<HTMLElement>('.questionnaire')]
    .find((c) => c.querySelector('h2')?.textContent?.trim() === titre) as HTMLElement;
  const bouton = (zone: HTMLElement, texte: string) =>
    [...zone.querySelectorAll('button')].find((b) => b.textContent?.includes(texte)) as HTMLButtonElement | undefined;

  afterEach(() => http.verify());

  it('montre le modèle et un questionnaire verrouillé sans bouton de suppression', async () => {
    const racine = await afficher([
      resume('m', 'Insertion professionnelle', { modele: true }),
      resume('v', 'Gala 2025', { verrouille: true }),
      resume('l', 'Gala 2026', { nombreSections: 1, nombreQuestions: 1 }),
    ]);
    expect(carte(racine, 'Insertion professionnelle').textContent).toContain('Modèle');
    expect(bouton(carte(racine, 'Insertion professionnelle'), 'Supprimer')).toBeUndefined();
    expect(carte(racine, 'Gala 2025').textContent).toContain('Utilisé par une campagne');
    expect(bouton(carte(racine, 'Gala 2025'), 'Supprimer')).toBeUndefined();
    expect(carte(racine, 'Gala 2026').textContent).toContain('1 section');
    expect(bouton(carte(racine, 'Gala 2026'), 'Supprimer')).toBeDefined();
  });

  it('duplique puis ouvre la copie dans l’éditeur', async () => {
    const racine = await afficher([resume('m', 'Insertion professionnelle', { modele: true })]);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    bouton(carte(racine, 'Insertion professionnelle'), 'Dupliquer')?.click();
    http.expectOne({ method: 'POST', url: `${BASE}/m/dupliquer` }).flush({ id: 'copie' });
    await fixture.whenStable();
    expect(navigate).toHaveBeenCalledWith(['/admin/enquetes/questionnaires', 'copie']);
  });

  it('demande confirmation avant de supprimer et affiche l’erreur du serveur sur la ligne', async () => {
    const racine = await afficher([resume('l', 'Gala 2026')]);
    bouton(carte(racine, 'Gala 2026'), 'Supprimer')?.click();
    fixture.detectChanges();
    expect(racine.querySelector('.confirmation')?.textContent).toContain('Supprimer définitivement');
    http.expectNone(`${BASE}/l`);

    bouton(racine.querySelector('.confirmation') as HTMLElement, 'Supprimer')?.click();
    http.expectOne({ method: 'DELETE', url: `${BASE}/l` })
      .flush({ message: 'Ce questionnaire est utilisé par une campagne lancée : il ne se supprime plus.' },
        { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();
    expect(carte(racine, 'Gala 2026').querySelector('[role="alert"]')?.textContent).toContain('ne se supprime plus');
  });
});
