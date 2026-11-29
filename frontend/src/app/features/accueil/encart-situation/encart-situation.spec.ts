import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from '../../../core/services/auth/auth-service';
import { SituationMembre } from '../../../core/services/models/statistiques.model';
import { EncartSituation } from './encart-situation';

describe('EncartSituation', () => {
  let fixture: ComponentFixture<EncartSituation>;
  let http: HttpTestingController;
  const role = signal<{ role: string } | null>({ role: 'ALUMNI' });

  beforeEach(async () => {
    role.set({ role: 'ALUMNI' });
    await TestBed.configureTestingModule({
      imports: [EncartSituation],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
        { provide: AuthService, useValue: { utilisateur: role } }],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  const situation = (modif: Partial<SituationMembre> = {}): SituationMembre =>
    ({ situation: null, declareeLe: null, posteEnCours: false, aDemander: true, ...modif });
  const racine = () => fixture.nativeElement as HTMLElement;
  const bouton = (texte: string) =>
    [...racine().querySelectorAll('button')].find((b) => b.textContent?.trim() === texte) as HTMLButtonElement;

  async function ouvrir(reponse: SituationMembre) {
    fixture = TestBed.createComponent(EncartSituation);
    fixture.detectChanges();
    http.expectOne('/api/profil/me/situation').flush(reponse);
    await fixture.whenStable();
    fixture.detectChanges();
  }

  it('pose la question quand le serveur la demande, et l’enregistre en un clic', async () => {
    await ouvrir(situation());
    expect(racine().textContent).toContain('Où en êtes-vous ?');

    bouton('En recherche d’emploi').click();
    const requete = http.expectOne('/api/profil/me/situation');
    expect(requete.request.method).toBe('PUT');
    expect(requete.request.body).toEqual({ situation: 'EN_RECHERCHE' });
    requete.flush(situation({ situation: 'EN_RECHERCHE', aDemander: false }));
    await fixture.whenStable();
    fixture.detectChanges();

    expect(racine().textContent).toContain('Merci, votre situation est enregistrée.');
  });

  it('propose d’ajouter le poste quand on se dit en poste sans poste en cours', async () => {
    await ouvrir(situation());
    bouton('En poste').click();
    http.expectOne('/api/profil/me/situation').flush(situation({ situation: 'EN_POSTE', aDemander: false, posteEnCours: false }));
    await fixture.whenStable();
    fixture.detectChanges();

    expect(racine().querySelector('a[href="/profil/parametres#experiences"]')?.textContent).toContain('Ajouter mon poste');
  });

  it('« Plus tard » reporte l’encart côté serveur et le masque', async () => {
    await ouvrir(situation());
    bouton('Plus tard').click();
    const requete = http.expectOne('/api/profil/me/situation/report');
    expect(requete.request.method).toBe('POST');
    requete.flush(situation({ aDemander: false }));
    await fixture.whenStable();
    fixture.detectChanges();

    expect(racine().querySelector('section')).toBeNull();
  });

  it('reste caché quand rien n’est à demander, et ne demande rien hors des alumni', async () => {
    await ouvrir(situation({ aDemander: false, situation: 'EN_POSTE' }));
    expect(racine().querySelector('section')).toBeNull();

    role.set({ role: 'ETUDIANT' });
    fixture = TestBed.createComponent(EncartSituation);
    fixture.detectChanges();
    http.expectNone('/api/profil/me/situation');
  });
});
