import { TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';
import { vi } from 'vitest';

import { OrganismeSuggestion } from '../../../../core/services/models/organisme.model';
import { EquipeOrganismeService } from '../../../../core/services/organisme/equipe-organisme';
import { RechercheOrganismes } from './recherche-organismes';

describe('RechercheOrganismes', () => {
  const reponses: Subject<OrganismeSuggestion[]>[] = [];
  const service = {
    organismesARejoindre: vi.fn(() => {
      const reponse = new Subject<OrganismeSuggestion[]>();
      reponses.push(reponse);
      return reponse;
    }),
  };
  let recherche: RechercheOrganismes;

  beforeEach(() => {
    vi.useFakeTimers();
    reponses.length = 0;
    service.organismesARejoindre.mockClear();
    TestBed.configureTestingModule({ providers: [{ provide: EquipeOrganismeService, useValue: service }] });
    recherche = TestBed.runInInjectionContext(() => new RechercheOrganismes());
  });

  afterEach(() => vi.useRealTimers());

  it('n’interroge le serveur qu’à partir de deux caractères, une fois la frappe posée', () => {
    recherche.saisir('s');
    vi.advanceTimersByTime(300);
    expect(service.organismesARejoindre).not.toHaveBeenCalled();

    recherche.saisir('so');
    recherche.saisir('son');
    vi.advanceTimersByTime(250);
    expect(service.organismesARejoindre).toHaveBeenCalledTimes(1);
    expect(service.organismesARejoindre).toHaveBeenCalledWith('son');
  });

  it('ignore une réponse arrivée après une saisie plus récente', () => {
    recherche.saisir('son');
    vi.advanceTimersByTime(250);
    recherche.saisir('sona');
    reponses[0].next([{ id: 'o-1', nom: 'Ancienne réponse' }]);

    expect(recherche.suggestions()).toEqual([]);
  });

  it('ferme la liste avec Échap et oublie le choix quand le nom change', () => {
    recherche.saisir('son');
    vi.advanceTimersByTime(250);
    reponses[0].next([{ id: 'o-1', nom: 'Sonatel' }]);
    expect(recherche.visible()).toBe(true);

    const echap = new KeyboardEvent('keydown', { key: 'Escape', cancelable: true });
    recherche.clavier(echap);
    expect(recherche.visible()).toBe(false);
    expect(echap.defaultPrevented).toBe(true);

    recherche.choisir({ id: 'o-1', nom: 'Sonatel' });
    recherche.saisir('Sonatel');
    expect(recherche.choisi()?.id).toBe('o-1');
    recherche.saisir('Sonatel SA');
    expect(recherche.choisi()).toBeNull();
  });

  it('parcourt les suggestions en boucle avec les flèches', () => {
    recherche.saisir('son');
    vi.advanceTimersByTime(250);
    reponses[0].next([{ id: 'o-1', nom: 'Sonatel' }, { id: 'o-2', nom: 'Sonacos' }]);

    recherche.clavier(new KeyboardEvent('keydown', { key: 'ArrowUp' }));
    expect(recherche.actif()).toBe(1);
    recherche.clavier(new KeyboardEvent('keydown', { key: 'ArrowDown' }));
    expect(recherche.actif()).toBe(0);
    expect(recherche.clavier(new KeyboardEvent('keydown', { key: 'Enter' }))).toEqual({ id: 'o-1', nom: 'Sonatel' });
  });
});
