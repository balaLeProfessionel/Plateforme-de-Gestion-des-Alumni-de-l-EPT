import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';

import { ResumeOrganismeAdmin } from '../../../core/services/models/equipe-organisme.model';
import { OrganismesDoublons } from './organismes-doublons';

const SONATEL: ResumeOrganismeAdmin = { id: 'o-1', nom: 'Sonatel', statut: 'ACTIF', etablissementEpt: false, comptes: 3 };
const SONATEL_SA: ResumeOrganismeAdmin = { id: 'o-2', nom: 'SONATEL S.A.', statut: 'EN_ATTENTE', etablissementEpt: false, comptes: 1 };
const EPT: ResumeOrganismeAdmin = { id: 'o-3', nom: 'École Polytechnique de Thiès', statut: 'ACTIF', etablissementEpt: true, comptes: 2 };

describe('OrganismesDoublons', () => {
  let http: HttpTestingController;

  function creer(doublons = [{ premier: SONATEL, second: SONATEL_SA }]) {
    TestBed.configureTestingModule({
      imports: [OrganismesDoublons],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(OrganismesDoublons);
    fixture.detectChanges();
    http.expectOne('/api/admin/organismes/doublons').flush(doublons);
    fixture.detectChanges();
    return fixture;
  }

  function bouton(page: HTMLElement, texte: string): HTMLButtonElement {
    return [...page.querySelectorAll<HTMLButtonElement>('button')].find((b) => b.textContent?.trim().startsWith(texte))!;
  }

  afterEach(() => {
    vi.useRealTimers();
    http.verify();
  });

  it('propose chaque paire suspecte dans les deux sens', () => {
    const page: HTMLElement = creer().nativeElement;

    const choix = [...page.querySelectorAll<HTMLButtonElement>('.paire button')];
    expect(choix).toHaveLength(2);
    expect(choix.every((b) => b.textContent?.includes('Garder celui-ci et fusionner l’autre'))).toBe(true);
    const descriptions = choix.map((b) => page.querySelector(`[id="${b.getAttribute('aria-describedby')}"]`)?.textContent);
    expect(descriptions).toEqual(['Sonatel', 'SONATEL S.A.']);
  });

  it('dit quand aucun doublon n’est suspecté', () => {
    const page: HTMLElement = creer([]).nativeElement;
    expect(page.textContent).toContain('Aucun nom d’organisme ne ressemble à un autre.');
  });

  it('fusionne après confirmation et détaille ce qui a été rattaché', async () => {
    const fixture = creer();
    const page: HTMLElement = fixture.nativeElement;

    page.querySelectorAll<HTMLButtonElement>('.paire button')[0].click();
    fixture.detectChanges();
    await fixture.whenStable();
    expect(page.querySelector('#titre-confirmation')?.textContent).toContain('Fusionner « SONATEL S.A. » dans « Sonatel »');
    expect(document.activeElement?.id).toBe('confirmation-fusion');
    http.expectNone('/api/admin/organismes/fusion');

    bouton(page, 'Confirmer la fusion').click();
    const requete = http.expectOne('/api/admin/organismes/fusion');
    expect(requete.request.body).toEqual({ gardeId: 'o-1', doublonId: 'o-2' });
    requete.flush({ gardeId: 'o-1', nom: 'Sonatel', rattaches: { comptes: 1, 'offres de stage': 2, conventions: 0 } });
    http.expectOne('/api/admin/organismes/doublons').flush([]);
    fixture.detectChanges();

    const resultat = page.querySelector('#resultat-fusion')!;
    expect(resultat.textContent).toContain('comptes : 1, offres de stage : 2');
    expect(resultat.textContent).not.toContain('conventions');
    expect(page.querySelector('#confirmation-fusion')).toBeNull();
  });

  it('montre le refus du serveur sans fermer la confirmation', () => {
    const fixture = creer();
    const page: HTMLElement = fixture.nativeElement;
    page.querySelectorAll<HTMLButtonElement>('.paire button')[1].click();
    fixture.detectChanges();

    bouton(page, 'Confirmer la fusion').click();
    http.expectOne('/api/admin/organismes/fusion')
      .flush({ message: 'Fusion impossible.' }, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();

    expect(page.querySelector('#confirmation-fusion [role="alert"]')?.textContent).toContain('Fusion impossible.');
  });

  it('permet une fusion au cas par cas, jamais de l’EPT comme doublon', () => {
    vi.useFakeTimers();
    const fixture = creer([]);
    const page: HTMLElement = fixture.nativeElement;
    const champ = page.querySelector<HTMLInputElement>('#recherche-organisme')!;
    champ.value = 'son';
    champ.dispatchEvent(new Event('input'));
    vi.advanceTimersByTime(300);
    const requete = http.expectOne((r) => r.url === '/api/admin/organismes');
    expect(requete.request.params.get('q')).toBe('son');
    requete.flush([SONATEL, SONATEL_SA, EPT]);
    fixture.detectChanges();

    const lignes = [...page.querySelectorAll('.resultats li')];
    expect(lignes).toHaveLength(3);
    expect(lignes[2].querySelectorAll('button')[1].disabled).toBe(true);

    lignes[1].querySelectorAll('button')[0].click();
    lignes[0].querySelectorAll('button')[1].click();
    fixture.detectChanges();
    expect(lignes[1].querySelectorAll('button')[0].getAttribute('aria-pressed')).toBe('true');
    bouton(page, 'Fusionner « Sonatel » dans « SONATEL S.A. »').click();
    fixture.detectChanges();
    expect(page.querySelector('#titre-confirmation')?.textContent).toContain('Fusionner « Sonatel » dans « SONATEL S.A. »');
  });
});
