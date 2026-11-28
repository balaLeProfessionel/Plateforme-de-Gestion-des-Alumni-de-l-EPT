import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Mock, vi } from 'vitest';

import { DifferencesCv } from '../../../../core/services/models/import-cv.model';
import { ApercuDifferences } from './apercu-differences';

describe('ApercuDifferences', () => {
  let fixture: ComponentFixture<ApercuDifferences>;
  let element: HTMLElement;
  let valider: Mock<(cles: string[]) => void>;

  const differences: DifferencesCv = {
    importId: 'import-1',
    identite: [
      { cle: 'identite.bio', champ: 'bio', actuel: 'Ma présentation', propose: 'Nouvelle présentation' },
      { cle: 'identite.telephone', champ: 'telephone', actuel: null, propose: '+221 77 000 00 00' }
    ],
    formations: [{
      cle: 'formation.1', nature: 'NOUVEAU', existanteId: null, organismeActuel: null,
      propose: { libelle: 'Certification cloud', etablissement: 'Ecole', typeFormation: 'CERTIFICATION',
        dateDebut: '2023-01', dateFin: '2023-03', enCours: false, description: null },
      changements: []
    }],
    experiences: [{
      cle: 'experience.0', nature: 'MODIFIE', existanteId: 'exp-1', organismeActuel: 'Entreprise',
      propose: { poste: 'Data engineer', organisme: 'Entreprise', typeContrat: null, dateDebut: '2022-03',
        dateFin: '2024-06', enCours: false, estStage: false, description: null },
      changements: [{ champ: 'dateFin', actuel: null, propose: '2024-06' }]
    }],
    competences: [{ cle: 'competence.spark', libelle: 'Spark' }],
    langues: [{ cle: 'langue.fr', nature: 'MODIFIE', code: 'fr', niveauActuel: 'COURANT', niveauPropose: 'BILINGUE' }]
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [ApercuDifferences] });
    fixture = TestBed.createComponent(ApercuDifferences);
    fixture.componentRef.setInput('differences', differences);
    valider = vi.fn<(cles: string[]) => void>();
    fixture.componentInstance.valider.subscribe(valider);
    fixture.detectChanges();
    element = fixture.nativeElement as HTMLElement;
  });

  function case_(cle: string): HTMLInputElement {
    return element.querySelector<HTMLInputElement>('#proposition-' + cle.replace('.', '-'))!;
  }

  it('coche les ajouts et jamais ce qui remplacerait une information saisie', () => {
    expect(case_('identite.telephone').checked).toBe(true);
    expect(case_('formation.1').checked).toBe(true);
    expect(case_('competence.spark').checked).toBe(true);
    expect(case_('identite.bio').checked).toBe(false);
    expect(case_('experience.0').checked).toBe(false);
    expect(case_('langue.fr').checked).toBe(false);
  });

  it('montre l avant et l après d une modification, lisiblement', () => {
    const texte = element.textContent ?? '';
    expect(texte).toContain('Actuellement : En cours');
    expect(texte).toContain('Dans le CV : juin 2024');
    expect(texte).toContain('Certification cloud');
    expect(texte).toContain('janv. 2023 – mars 2023');
  });

  it('envoie seulement les clés cochées', () => {
    case_('experience.0').click();
    case_('competence.spark').click();
    fixture.detectChanges();
    (element.querySelector('.btn-ept') as HTMLButtonElement).click();
    expect(valider).toHaveBeenCalledWith(
      expect.arrayContaining(['identite.telephone', 'formation.1', 'experience.0']));
    expect(valider.mock.calls[0][0]).toHaveLength(3);
  });

  it('ne valide rien quand tout est décoché', () => {
    const tout = Array.from(element.querySelectorAll<HTMLButtonElement>('.btn-lien'));
    tout[1].click();
    fixture.detectChanges();
    const bouton = element.querySelector('.btn-ept') as HTMLButtonElement;
    expect(bouton.disabled).toBe(true);
    expect(bouton.textContent).toContain('0 élément');
  });
});
