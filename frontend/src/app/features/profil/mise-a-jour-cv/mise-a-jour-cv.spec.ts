import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { ImportCvService } from '../../../core/services/import-cv/import-cv-service';
import { DifferencesCv, ImportCv } from '../../../core/services/models/import-cv.model';
import { MiseAJourCv } from './mise-a-jour-cv';

describe('MiseAJourCv', () => {
  let fixture: ComponentFixture<MiseAJourCv>;
  let composant: MiseAJourCv;
  let service: Record<string, ReturnType<typeof vi.fn>>;

  const vide: DifferencesCv = { importId: 'import-1', identite: [], formations: [], experiences: [], competences: [], langues: [] };
  const avecAjout: DifferencesCv = { ...vide, competences: [{ cle: 'competence.spark', libelle: 'Spark' }] };

  function creer(disponible = true): void {
    service = {
      disponibilite: vi.fn().mockReturnValue(of({ disponible, imagesAcceptees: false, fournisseur: 'Claude',
        fichiersMax: 6, tailleMaxOctets: 10 * 1024 * 1024 })),
      deposer: vi.fn().mockReturnValue(of(importCv('EN_COURS'))),
      consulter: vi.fn().mockReturnValue(of(importCv('PRET'))),
      differences: vi.fn().mockReturnValue(of(avecAjout)),
      appliquerSelection: vi.fn().mockReturnValue(of(importCv('VALIDE'))),
      abandonner: vi.fn().mockReturnValue(of(importCv('ABANDONNE')))
    };
    TestBed.configureTestingModule({
      imports: [MiseAJourCv],
      providers: [provideRouter([]), { provide: ImportCvService, useValue: service }]
    });
    fixture = TestBed.createComponent(MiseAJourCv);
    composant = fixture.componentInstance;
    fixture.detectChanges();
  }

  afterEach(() => vi.useRealTimers());

  it('explique quand l import de CV n est pas ouvert au compte', () => {
    creer(false);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Import de CV indisponible');
  });

  it('refuse un format inconnu avant tout envoi', () => {
    creer();
    choisir([new File(['x'], 'cv.txt', { type: 'text/plain' })]);
    expect(composant['erreur']()).toContain('Format non accepté');
    expect(composant['fichiers']()).toEqual([]);
  });

  it('dépose, attend l analyse, montre les différences puis applique la sélection', () => {
    vi.useFakeTimers();
    creer();
    choisir([new File(['x'], 'cv.pdf', { type: 'application/pdf' })]);
    composant['consentement'].set(true);
    composant['envoyer']();
    expect(composant['etat']()).toBe('analyse');

    vi.advanceTimersByTime(2000);
    expect(service['differences']).toHaveBeenCalledWith('import-1');
    expect(composant['etat']()).toBe('apercu');

    composant['appliquer'](['competence.spark']);
    expect(service['appliquerSelection']).toHaveBeenCalledWith('import-1', ['competence.spark']);
    expect(composant['etat']()).toBe('termine');
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('1 élément repris');
  });

  it('dit quand le CV n apporte rien de nouveau', () => {
    vi.useFakeTimers();
    creer();
    service['differences'].mockReturnValue(of(vide));
    choisir([new File(['x'], 'cv.pdf', { type: 'application/pdf' })]);
    composant['consentement'].set(true);
    composant['envoyer']();
    vi.advanceTimersByTime(2000);
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('rien à mettre à jour');
  });

  it('affiche l échec de l analyse (PDF illisible)', () => {
    vi.useFakeTimers();
    creer();
    service['consulter'].mockReturnValue(of({ ...importCv('ECHEC'), message: 'Ce PDF est illisible.' }));
    choisir([new File(['x'], 'cv.pdf', { type: 'application/pdf' })]);
    composant['consentement'].set(true);
    composant['envoyer']();
    vi.advanceTimersByTime(2000);
    expect(composant['etat']()).toBe('echec');
    expect(composant['erreur']()).toBe('Ce PDF est illisible.');
  });

  it('explique un envoi trop lourd', () => {
    creer();
    service['deposer'].mockReturnValue(throwError(() => ({ status: 413 })));
    choisir([new File(['x'], 'cv.pdf', { type: 'application/pdf' })]);
    composant['consentement'].set(true);
    composant['envoyer']();
    expect(composant['erreur']()).toContain('trop lourds');
  });

  it('abandonne l import quand on ne change rien', () => {
    vi.useFakeTimers();
    creer();
    choisir([new File(['x'], 'cv.pdf', { type: 'application/pdf' })]);
    composant['consentement'].set(true);
    composant['envoyer']();
    vi.advanceTimersByTime(2000);
    composant['annuler']();
    expect(service['abandonner']).toHaveBeenCalledWith('import-1');
    expect(composant['etat']()).toBe('choix');
  });

  function choisir(fichiers: File[]): void {
    const champ = document.createElement('input');
    champ.type = 'file';
    Object.defineProperty(champ, 'files', { value: fichiers });
    composant['choisir']({ target: champ } as unknown as Event);
  }

  function importCv(statut: ImportCv['statut']): ImportCv {
    return { id: 'import-1', statut, typeSource: 'TEXTE', message: null, profil: null, expireLe: null };
  }
});
