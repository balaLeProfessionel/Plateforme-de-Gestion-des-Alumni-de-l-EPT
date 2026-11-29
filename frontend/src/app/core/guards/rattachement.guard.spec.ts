import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRouteSnapshot, provideRouter, RouterStateSnapshot, UrlTree } from '@angular/router';
import { firstValueFrom, isObservable, Observable } from 'rxjs';

import { AuthService } from '../services/auth/auth-service';
import { rattachementOrganismeGuard } from './rattachement.guard';

describe('rattachementOrganismeGuard', () => {
  let http: HttpTestingController;
  let role = 'ORGANISME';
  let id = 'u-1';

  beforeEach(() => {
    role = 'ORGANISME';
    id = 'u-1';
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
        { provide: AuthService, useValue: { utilisateur: () => ({ id, role }) } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function verifier(): Promise<boolean | UrlTree> {
    const resultat = TestBed.runInInjectionContext(() =>
      rattachementOrganismeGuard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot));
    if (!isObservable(resultat)) throw new Error('observable attendu');
    return firstValueFrom(resultat as Observable<boolean | UrlTree>);
  }

  it('envoie une demande en attente vers sa page d’attente', async () => {
    const resultat = verifier();
    http.expectOne('/api/organisme/me/rattachement').flush({ etat: 'DEMANDE_EN_ATTENTE', organismeId: 'o-1', organismeNom: 'Sonatel', role: null });

    expect(String(await resultat)).toBe('/organisme/attente');
  });

  it('laisse passer un compte rattaché et ne le revérifie pas ensuite', async () => {
    const premier = verifier();
    http.expectOne('/api/organisme/me/rattachement').flush({ etat: 'RATTACHE', organismeId: 'o-1', organismeNom: 'Sonatel', role: 'RECRUTEUR' });
    expect(await premier).toBe(true);

    expect(await verifier()).toBe(true);
    http.expectNone('/api/organisme/me/rattachement');
  });

  it('revérifie pour un autre compte connecté ensuite', async () => {
    const premier = verifier();
    http.expectOne('/api/organisme/me/rattachement').flush({ etat: 'RATTACHE', organismeId: 'o-1', organismeNom: 'Sonatel', role: 'RECRUTEUR' });
    await premier;

    id = 'u-2';
    const second = verifier();
    http.expectOne('/api/organisme/me/rattachement').flush({ etat: 'DEMANDE_EN_ATTENTE', organismeId: 'o-1', organismeNom: 'Sonatel', role: null });
    expect(String(await second)).toBe('/organisme/attente');
  });

  it('ne concerne pas les autres profils', async () => {
    role = 'ALUMNI';
    expect(await verifier()).toBe(true);
    http.expectNone('/api/organisme/me/rattachement');
  });
});
