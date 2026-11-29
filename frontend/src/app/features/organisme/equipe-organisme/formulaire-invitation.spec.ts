import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { vi } from 'vitest';

import { FormulaireInvitation } from './formulaire-invitation';

describe('FormulaireInvitation', () => {
  let http: HttpTestingController;

  function creer() {
    TestBed.configureTestingModule({
      imports: [FormulaireInvitation],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(FormulaireInvitation);
    fixture.detectChanges();
    return fixture;
  }

  function saisir(page: HTMLElement, email: string, role?: string) {
    const champ = page.querySelector<HTMLInputElement>('#email-invitation')!;
    champ.value = email;
    champ.dispatchEvent(new Event('input'));
    if (role) {
      const choix = page.querySelector<HTMLSelectElement>('#role-invitation')!;
      choix.value = role;
      choix.dispatchEvent(new Event('input'));
      choix.dispatchEvent(new Event('change'));
    }
  }

  afterEach(() => http.verify());

  it('n’envoie rien sans adresse valide et signale l’erreur sur le champ', async () => {
    const fixture = creer();
    const page: HTMLElement = fixture.nativeElement;
    saisir(page, 'pas-une-adresse');

    page.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
    fixture.detectChanges();

    const champ = page.querySelector('#email-invitation')!;
    expect(champ.getAttribute('aria-invalid')).toBe('true');
    expect(champ.getAttribute('aria-describedby')).toBe('erreur-email-invitation');
    expect(page.textContent).toContain('Cette adresse e-mail n’est pas valide.');
    http.expectNone('/api/organisme/equipe/invitations');
  });

  it('invite un collègue avec le rôle choisi et vide le formulaire', async () => {
    const fixture = creer();
    const page: HTMLElement = fixture.nativeElement;
    const invitee = vi.fn();
    fixture.componentInstance.invitee.subscribe(invitee);
    saisir(page, ' ibou@sonatel.sn ', 'ADMINISTRATEUR');

    page.querySelector('form')!.dispatchEvent(new Event('submit'));
    const requete = http.expectOne('/api/organisme/equipe/invitations');
    expect(requete.request.body).toEqual({ email: 'ibou@sonatel.sn', role: 'ADMINISTRATEUR' });
    const invitation = { id: 'i-2', email: 'ibou@sonatel.sn', role: 'ADMINISTRATEUR', inviteePar: 'Awa Diop', expireLe: '2026-12-05T00:00:00Z' };
    requete.flush(invitation);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(invitee).toHaveBeenCalledWith(invitation);
    expect(page.textContent).toContain('Invitation envoyée à ibou@sonatel.sn.');
    const champ = page.querySelector<HTMLInputElement>('#email-invitation')!;
    expect(champ.value).toBe('');
    // Le champ vidé ne passe pas en erreur : le formulaire repart propre pour l’invitation suivante.
    expect(champ.getAttribute('aria-invalid')).toBeNull();
    expect(page.textContent).not.toContain('Indiquez l’adresse e-mail de votre collègue.');
  });

  it('affiche le refus du serveur, par exemple une adresse déjà inscrite', async () => {
    const fixture = creer();
    const page: HTMLElement = fixture.nativeElement;
    saisir(page, 'awa@sonatel.sn');

    page.querySelector('form')!.dispatchEvent(new Event('submit'));
    http.expectOne('/api/organisme/equipe/invitations')
      .flush({ message: 'Un compte existe déjà avec cette adresse.' }, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(page.querySelector('[role="alert"]')?.textContent).toContain('Un compte existe déjà avec cette adresse.');
  });
});
