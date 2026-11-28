import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { Mock, vi } from 'vitest';

import { Profil } from '../../../../core/services/models/profil.model';
import { ProfilService } from '../../../../core/services/profil/profil-service';
import { PhotoProfil } from './photo-profil';

describe('PhotoProfil', () => {
  let fixture: ComponentFixture<PhotoProfil>;
  let composant: PhotoProfil;
  let element: HTMLElement;
  let service: { modifierPhoto: ReturnType<typeof vi.fn>; supprimerPhoto: ReturnType<typeof vi.fn> };
  let modifiee: Mock<(profil: Profil) => void>;

  beforeEach(() => {
    HTMLDialogElement.prototype.showModal ??= function (this: HTMLDialogElement) { this.open = true; };
    HTMLDialogElement.prototype.close ??= function (this: HTMLDialogElement) { this.open = false; };
    URL.createObjectURL ??= () => 'blob:apercu';
    URL.revokeObjectURL ??= () => undefined;
    service = {
      modifierPhoto: vi.fn().mockReturnValue(of({ urlPhoto: '/api/photos/nouvelle.jpg', nom: 'Diop', prenom: 'Awa' } as Profil)),
      supprimerPhoto: vi.fn().mockReturnValue(of({ urlPhoto: null, nom: 'Diop', prenom: 'Awa' } as Profil))
    };
    TestBed.configureTestingModule({ imports: [PhotoProfil], providers: [{ provide: ProfilService, useValue: service }] });
    fixture = TestBed.createComponent(PhotoProfil);
    composant = fixture.componentInstance;
    fixture.componentRef.setInput('urlPhoto', '/api/photos/ancienne.jpg');
    fixture.componentRef.setInput('prenom', 'Awa');
    fixture.componentRef.setInput('nom', 'Diop');
    fixture.componentRef.setInput('modifiable', true);
    modifiee = vi.fn<(profil: Profil) => void>();
    composant.modifiee.subscribe(modifiee);
    fixture.detectChanges();
    element = fixture.nativeElement as HTMLElement;
  });

  it('n offre aucune action sur le profil d un autre membre', () => {
    fixture.componentRef.setInput('modifiable', false);
    fixture.detectChanges();
    expect(element.querySelector('.bouton-photo')).toBeNull();
  });

  it('ouvre un menu avec changer et supprimer', () => {
    const bouton = element.querySelector<HTMLButtonElement>('.bouton-photo')!;
    expect(bouton.getAttribute('aria-expanded')).toBe('false');
    bouton.click();
    fixture.detectChanges();
    expect(bouton.getAttribute('aria-expanded')).toBe('true');
    expect(element.querySelector('#menu-photo')?.textContent).toContain('Changer la photo');
    expect(element.querySelector('#menu-photo')?.textContent).toContain('Supprimer la photo');
  });

  it('explique pourquoi un fichier est refusé', async () => {
    await composant['choisir'](evenement(new File(['x'], 'photo.gif', { type: 'image/gif' })));
    fixture.detectChanges();
    await fixture.whenStable();
    expect(element.querySelector('dialog')?.open).toBe(true);
    expect(element.querySelector('[role="alert"]')?.textContent).toContain('JPEG ou PNG');
  });

  it('envoie la photo recadrée après l aperçu, puis prévient le profil', async () => {
    composant['recadree'](new File(['x'], 'photo.jpg', { type: 'image/jpeg' }));
    fixture.detectChanges();
    expect(element.querySelector('dialog h2')?.textContent).toContain('Aperçu');

    await composant['enregistrer']();
    fixture.detectChanges();
    expect(service.modifierPhoto).toHaveBeenCalledWith(expect.any(File));
    expect(modifiee).toHaveBeenCalledWith(expect.objectContaining({ urlPhoto: '/api/photos/nouvelle.jpg' }));
    expect(element.querySelector('dialog')?.open).toBe(false);
    expect(element.querySelector('[role="status"]')?.textContent).toContain('mise à jour');
  });

  it('garde la fenêtre ouverte avec le message du serveur en cas d échec', async () => {
    service.modifierPhoto.mockReturnValue(throwError(() => ({ error: { message: 'La photo ne doit pas dépasser 5 Mo.' } })));
    composant['recadree'](new File(['x'], 'photo.jpg', { type: 'image/jpeg' }));
    await composant['enregistrer']();
    fixture.detectChanges();
    await fixture.whenStable();
    expect(element.querySelector('dialog')?.open).toBe(true);
    expect(element.querySelector('[role="alert"]')?.textContent).toContain('5 Mo');
  });

  it('demande confirmation avant de supprimer', async () => {
    composant['demanderSuppression']();
    fixture.detectChanges();
    expect(element.querySelector('dialog h2')?.textContent).toContain('Supprimer votre photo');
    expect(service.supprimerPhoto).not.toHaveBeenCalled();
    await composant['supprimer']();
    expect(modifiee).toHaveBeenCalledWith(expect.objectContaining({ urlPhoto: null }));
  });

  function evenement(fichier: File): Event {
    const champ = document.createElement('input');
    champ.type = 'file';
    Object.defineProperty(champ, 'files', { value: [fichier] });
    return { target: champ } as unknown as Event;
  }
});
