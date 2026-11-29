import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { Observable, of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { AuthService } from '../../../core/services/auth/auth-service';
import { Rattachement } from '../../../core/services/models/equipe-organisme.model';
import { EquipeOrganismeService } from '../../../core/services/organisme/equipe-organisme';
import { AttenteRattachement } from './attente-rattachement';

describe('AttenteRattachement', () => {
  const equipeService = { rattachement: vi.fn() };
  const authService = { logout: vi.fn() };

  function creer(reponse: Observable<Rattachement>) {
    equipeService.rattachement.mockReturnValue(reponse);
    TestBed.configureTestingModule({
      imports: [AttenteRattachement],
      providers: [
        provideRouter([]),
        { provide: EquipeOrganismeService, useValue: equipeService },
        { provide: AuthService, useValue: authService },
      ],
    });
    const fixture = TestBed.createComponent(AttenteRattachement);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('annonce la demande en attente sans rien montrer de privé', () => {
    const page = creer(of({ etat: 'DEMANDE_EN_ATTENTE', organismeId: null, organismeNom: 'Sonatel', role: null }));

    expect(page.querySelector('h1')?.textContent).toContain('Demande envoyée à Sonatel');
    expect(page.textContent).toContain('ne vous sont pas accessibles');
    expect(page.querySelector('a[href="/accueil"]')).toBeNull();
  });

  it('ouvre l’espace une fois la demande acceptée', () => {
    const page = creer(of({ etat: 'RATTACHE', organismeId: 'org-1', organismeNom: 'Sonatel', role: 'RECRUTEUR' }));

    expect(page.querySelector('h1')?.textContent).toContain('Bienvenue chez Sonatel');
    expect(page.querySelector('a[href="/accueil"]')).not.toBeNull();
  });

  it('propose de réessayer quand la vérification échoue', () => {
    const page = creer(throwError(() => new Error('réseau')));

    expect(page.querySelector('[role="alert"]')?.textContent).toContain('Impossible de vérifier');
    equipeService.rattachement.mockReturnValue(of({ etat: 'AUCUN', organismeId: null, organismeNom: null, role: null }));
    (page.querySelector('.btn-ept') as HTMLButtonElement).click();
    TestBed.tick();
    expect(page.querySelector('h1')?.textContent).toContain('Aucun organisme');
  });

  it('déconnecte et ramène à la connexion', () => {
    const page = creer(of({ etat: 'DEMANDE_EN_ATTENTE', organismeId: null, organismeNom: 'Sonatel', role: null }));
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    (page.querySelector('.btn-passer') as HTMLButtonElement).click();

    expect(authService.logout).toHaveBeenCalled();
    expect(navigate).toHaveBeenCalledWith(['/connexion']);
  });
});
