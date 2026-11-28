import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { BandeauEnquetes } from './bandeau-enquetes';

describe('BandeauEnquetes', () => {
  let http: HttpTestingController;

  const afficher = async (reponse: object, statut = 200) => {
    TestBed.configureTestingModule({
      imports: [BandeauEnquetes],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(BandeauEnquetes);
    fixture.detectChanges();
    http.expectOne('/api/enquetes/a-remplir').flush(reponse, { status: statut, statusText: statut === 200 ? 'OK' : 'Erreur' });
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  };

  afterEach(() => http.verify());

  it('liste les enquêtes à remplir avec un lien vers chacune', async () => {
    const racine = await afficher([
      { campagneId: 'c1', titre: 'Insertion 2026', dateCloture: '2026-12-31T18:00:00Z', commencee: true },
    ]);
    expect(racine.querySelector('h2')?.textContent).toContain('Une enquête attend votre réponse');
    expect(racine.querySelector('a')?.getAttribute('href')).toBe('/enquetes/c1');
    expect(racine.textContent).toContain('Commencée');
  });

  it('ne montre rien sans enquête ou en cas d’erreur', async () => {
    expect((await afficher([])).querySelector('section')).toBeNull();
    TestBed.resetTestingModule();
    expect((await afficher({ message: 'erreur' }, 500)).querySelector('section')).toBeNull();
  });
});
