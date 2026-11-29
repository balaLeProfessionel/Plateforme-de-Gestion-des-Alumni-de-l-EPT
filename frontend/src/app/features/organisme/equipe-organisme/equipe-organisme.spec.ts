import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';

import { EquipeOrganisme as Equipe } from '../../../core/services/models/equipe-organisme.model';
import { EquipeOrganisme } from './equipe-organisme';

const MOI = { id: 'u-1', prenom: 'Awa', nom: 'Diop', email: 'awa@sonatel.sn', urlPhoto: null,
  role: 'ADMINISTRATEUR' as const, statut: 'ACTIF' as const, moi: true };
const COLLEGUE = { id: 'u-2', prenom: 'Modou', nom: 'Fall', email: 'modou@sonatel.sn', urlPhoto: null,
  role: 'RECRUTEUR' as const, statut: 'ACTIF' as const, moi: false };

function equipe(partiel: Partial<Equipe> = {}): Equipe {
  return {
    organismeId: 'org-1', organismeNom: 'Sonatel', monRole: 'ADMINISTRATEUR',
    membres: [MOI, COLLEGUE],
    demandes: [{ id: 'd-1', prenom: 'Fatou', nom: 'Ba', email: 'fatou@sonatel.sn', dateDemande: '2026-11-20T10:00:00Z' }],
    invitations: [{ id: 'i-1', email: 'ibou@sonatel.sn', role: 'RECRUTEUR', inviteePar: 'Awa Diop', expireLe: '2026-12-01T10:00:00Z' }],
    ...partiel,
  };
}

describe('EquipeOrganisme', () => {
  let http: HttpTestingController;

  function creer(reponse: Equipe = equipe()) {
    TestBed.configureTestingModule({
      imports: [EquipeOrganisme],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(EquipeOrganisme);
    fixture.detectChanges();
    http.expectOne('/api/organisme/equipe').flush(reponse);
    fixture.detectChanges();
    return fixture;
  }

  function boutons(page: HTMLElement, texte: string): HTMLButtonElement[] {
    return [...page.querySelectorAll<HTMLButtonElement>('button')].filter((b) => b.textContent?.trim() === texte);
  }

  afterEach(() => http.verify());

  it('montre membres, demandes et invitations à un administrateur', () => {
    const page: HTMLElement = creer().nativeElement;

    expect(page.querySelector('h1')?.textContent).toContain('Équipe de Sonatel');
    expect(page.textContent).toContain('Awa Diop');
    expect(page.textContent).toContain('(vous)');
    expect(page.textContent).toContain('Fatou Ba');
    expect(page.textContent).toContain('ibou@sonatel.sn');
    expect(page.querySelector('app-formulaire-invitation')).not.toBeNull();
    // Son propre compte ne se retire pas : un seul bouton Retirer, pour le collègue.
    expect(boutons(page, 'Retirer')).toHaveLength(1);
  });

  it('ne donne à un recruteur que la liste des membres', () => {
    const page: HTMLElement = creer(equipe({ monRole: 'RECRUTEUR', demandes: [], invitations: [] })).nativeElement;

    expect(page.textContent).not.toContain('Demandes pour rejoindre');
    expect(page.querySelector('app-formulaire-invitation')).toBeNull();
    expect(boutons(page, 'Retirer')).toHaveLength(0);
    expect(page.textContent).toContain('Seuls les administrateurs');
  });

  it('accepte une demande avec le rôle choisi puis recharge l’équipe', () => {
    const fixture = creer();
    const page: HTMLElement = fixture.nativeElement;
    const role = page.querySelector<HTMLSelectElement>('#role-demande-d-1')!;
    role.value = 'ADMINISTRATEUR';
    role.dispatchEvent(new Event('change'));
    boutons(page, 'Accepter')[0].click();

    const requete = http.expectOne('/api/organisme/equipe/demandes/d-1/accepter');
    expect(requete.request.body).toEqual({ role: 'ADMINISTRATEUR' });
    requete.flush(null);
    http.expectOne('/api/organisme/equipe').flush(equipe({ demandes: [] }));
    fixture.detectChanges();

    expect(page.textContent).toContain('Fatou Ba a rejoint l’équipe.');
    expect(page.textContent).toContain('Aucune demande en attente.');
  });

  it('demande une confirmation avant de retirer un membre, puis place le focus sur le résultat', async () => {
    const fixture = creer();
    const page: HTMLElement = fixture.nativeElement;

    boutons(page, 'Retirer')[0].click();
    fixture.detectChanges();
    await fixture.whenStable();
    http.expectNone('/api/organisme/equipe/membres/u-2/retirer');
    const confirmer = page.querySelector<HTMLButtonElement>('#confirmer-retirer-u-2')!;
    expect(document.activeElement).toBe(confirmer);

    confirmer.click();
    http.expectOne('/api/organisme/equipe/membres/u-2/retirer').flush(null);
    http.expectOne('/api/organisme/equipe').flush(equipe({ membres: [MOI] }));
    fixture.detectChanges();
    await fixture.whenStable();
    expect(page.textContent).toContain('ses offres restent à l’organisme');
    expect(document.activeElement?.id).toBe('resultat-equipe');
  });

  it('annule la confirmation sans rien envoyer', () => {
    const fixture = creer();
    const page: HTMLElement = fixture.nativeElement;

    boutons(page, 'Refuser')[0].click();
    fixture.detectChanges();
    boutons(page, 'Annuler')[0].click();
    fixture.detectChanges();

    expect(page.querySelector('#confirmer-refuser-d-1')).toBeNull();
    http.expectNone('/api/organisme/equipe/demandes/d-1/refuser');
  });

  it('empêche de retirer ou rétrograder le dernier administrateur', () => {
    const autreAdmin = { ...COLLEGUE, role: 'ADMINISTRATEUR' as const };
    const fixture = creer(equipe({ membres: [{ ...MOI, role: 'RECRUTEUR' }, autreAdmin], monRole: 'ADMINISTRATEUR' }));
    const page: HTMLElement = fixture.nativeElement;

    expect(page.querySelector<HTMLSelectElement>('#role-membre-u-2')!.disabled).toBe(true);
    expect(boutons(page, 'Retirer')[0].disabled).toBe(true);
  });

  it('affiche le message du serveur quand une action est refusée', () => {
    const fixture = creer();
    const page: HTMLElement = fixture.nativeElement;
    const role = page.querySelector<HTMLSelectElement>('#role-membre-u-2')!;
    role.value = 'ADMINISTRATEUR';
    role.dispatchEvent(new Event('change'));

    http.expectOne('/api/organisme/equipe/membres/u-2/role')
      .flush({ message: 'Action impossible.' }, { status: 409, statusText: 'Conflict' });
    http.expectOne('/api/organisme/equipe').flush(equipe());
    fixture.detectChanges();

    expect(page.querySelector('[role="alert"]')?.textContent).toContain('Action impossible.');
  });

  it('propose de réessayer quand l’équipe ne se charge pas', () => {
    TestBed.configureTestingModule({
      imports: [EquipeOrganisme],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(EquipeOrganisme);
    fixture.detectChanges();
    http.expectOne('/api/organisme/equipe').flush(null, { status: 500, statusText: 'Erreur' });
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('L’équipe n’a pas pu être chargée');
    boutons(fixture.nativeElement, 'Réessayer')[0].click();
    http.expectOne('/api/organisme/equipe').flush(equipe());
  });
});
