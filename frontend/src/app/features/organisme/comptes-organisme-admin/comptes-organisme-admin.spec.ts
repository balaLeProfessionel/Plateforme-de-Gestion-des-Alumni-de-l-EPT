import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';

import { ComptesOrganismeAdmin } from './comptes-organisme-admin';

describe('ComptesOrganismeAdmin', () => {
  let http: HttpTestingController;

  function creer() {
    TestBed.configureTestingModule({
      imports: [ComptesOrganismeAdmin],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(ComptesOrganismeAdmin);
    fixture.componentRef.setInput('organismeId', 'org-1');
    fixture.detectChanges();
    return fixture;
  }

  afterEach(() => http.verify());

  it('liste les comptes représentants et les demandes en attente', () => {
    const fixture = creer();
    http.expectOne('/api/admin/organismes/org-1').flush({
      id: 'org-1', nom: 'Sonatel', statut: 'ACTIF', etablissementEpt: false,
      comptes: [
        { id: 'u-1', prenom: 'Awa', nom: 'Diop', email: 'awa@sonatel.sn', role: 'ADMINISTRATEUR', statut: 'ACTIF' },
        { id: 'u-2', prenom: 'Modou', nom: 'Fall', email: 'modou@sonatel.sn', role: 'RECRUTEUR', statut: 'SUSPENDU' },
      ],
      demandes: [{ id: 'u-3', prenom: 'Fatou', nom: 'Ba', email: 'fatou@sonatel.sn', role: null, statut: 'ACTIF' }],
    });
    fixture.detectChanges();
    const page: HTMLElement = fixture.nativeElement;

    expect(page.textContent).toContain('Awa Diop');
    expect(page.textContent).toContain('Administrateur · Actif');
    expect(page.textContent).toContain('Recruteur · Désactivé');
    expect(page.querySelector('h3')?.textContent).toBe('Demandes en attente');
    expect(page.querySelector('a[href="/admin/comptes/u-3"]')).not.toBeNull();
  });

  it('propose de réessayer en cas d’erreur', () => {
    const fixture = creer();
    http.expectOne('/api/admin/organismes/org-1').flush(null, { status: 500, statusText: 'Erreur' });
    fixture.detectChanges();

    (fixture.nativeElement.querySelector('button.lien') as HTMLButtonElement).click();
    http.expectOne('/api/admin/organismes/org-1').flush({
      id: 'org-1', nom: 'Sonatel', statut: 'ACTIF', etablissementEpt: false, comptes: [], demandes: [],
    });
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Aucun compte ne représente cet organisme.');
  });
});
