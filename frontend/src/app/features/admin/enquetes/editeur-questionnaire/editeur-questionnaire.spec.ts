import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { BehaviorSubject } from 'rxjs';

import { Questionnaire, QuestionnaireRequest } from '../../../../core/services/models/enquete.model';
import { EditeurQuestionnaire } from './editeur-questionnaire';

const BASE = '/api/admin/enquetes/questionnaires';
const existant = (autres: Partial<Questionnaire> = {}): Questionnaire => ({
  id: 'q1', titre: 'Gala 2026', description: null, modele: false, verrouille: false, version: 3,
  creeLe: '2026-11-20T10:00:00Z', modifieLe: '2026-11-20T10:00:00Z',
  sections: [{ id: 's1', titre: 'Accueil', description: null, questions: [
    { id: 'qa', libelle: 'Comment nous avez-vous connus ?', aide: null, type: 'CHOIX_UNIQUE', obligatoire: true,
      options: [{ id: 'o1', libelle: 'E-mail' }, { id: 'o2', libelle: 'Affiche' }] },
    { id: 'qb', libelle: 'Note', aide: null, type: 'ECHELLE', obligatoire: false, options: [] },
  ] }],
  ...autres,
});

describe('EditeurQuestionnaire', () => {
  let fixture: ComponentFixture<EditeurQuestionnaire>;
  let http: HttpTestingController;
  let racine: HTMLElement;

  const afficher = async (id: string | null, questionnaire?: Questionnaire) => {
    TestBed.configureTestingModule({
      imports: [EditeurQuestionnaire],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
        { provide: ActivatedRoute, useValue: { paramMap: new BehaviorSubject(convertToParamMap(id ? { id } : {})) } }],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(EditeurQuestionnaire);
    fixture.detectChanges();
    if (id && questionnaire) http.expectOne(`${BASE}/${id}`).flush(questionnaire);
    await fixture.whenStable();
    fixture.detectChanges();
    racine = fixture.nativeElement as HTMLElement;
  };
  const saisir = (selecteur: string, valeur: string) => {
    const champ = racine.querySelector(selecteur) as HTMLInputElement;
    champ.value = valeur;
    champ.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  };
  const bouton = (texte: string) =>
    [...racine.querySelectorAll('button')].find((b) => b.textContent?.includes(texte)) as HTMLButtonElement | undefined;
  const soumettre = async () => {
    racine.querySelector('form')?.dispatchEvent(new Event('submit', { cancelable: true }));
    fixture.detectChanges();
    await fixture.whenStable();
  };

  afterEach(() => http.verify());

  it('crée un questionnaire et envoie seulement les options des questions à choix', async () => {
    await afficher(null);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    saisir('#questionnaire-titre', '  Satisfaction  ');
    saisir('#q-0-0-libelle', 'Votre filière ?');
    saisir('#q-0-0-option-0', 'GIT');
    saisir('#q-0-0-option-1', 'Génie civil');
    bouton('Ajouter une question')?.click();
    fixture.detectChanges();
    saisir('#q-0-1-libelle', 'Année de sortie');
    const type = racine.querySelector('#q-0-1-type') as HTMLSelectElement;
    type.value = 'NOMBRE';
    type.dispatchEvent(new Event('input'));   // Signal Forms écoute « input » (le navigateur envoie input puis change)
    fixture.detectChanges();

    await soumettre();
    const requete = http.expectOne({ method: 'POST', url: BASE });
    const corps = requete.request.body as QuestionnaireRequest;
    expect(corps.titre).toBe('Satisfaction');
    expect(corps.sections[0].questions.map((q) => [q.type, q.options.length])).toEqual([['CHOIX_UNIQUE', 2], ['NOMBRE', 0]]);
    requete.flush(existant({ id: 'nouveau' }));
    await vi.waitFor(() =>
      expect(navigate).toHaveBeenCalledWith(['/admin/enquetes/questionnaires', 'nouveau'], { replaceUrl: true }));
  });

  it('n’envoie rien tant qu’une question à choix a moins de deux choix', async () => {
    await afficher(null);
    saisir('#questionnaire-titre', 'Court');
    saisir('#q-0-0-libelle', 'Oui ou non ?');
    saisir('#q-0-0-option-0', 'Oui');
    (racine.querySelector('[aria-label="Retirer le choix 2"]') as HTMLButtonElement).click();
    fixture.detectChanges();
    await soumettre();
    http.expectNone({ method: 'POST', url: BASE });
    expect(racine.textContent).toContain('Proposez au moins deux choix.');
  });

  it('réordonne les questions avec les boutons et renvoie la version lue', async () => {
    await afficher('q1', existant());
    const premiereQuestion = racine.querySelector('app-edition-question') as HTMLElement;
    [...premiereQuestion.querySelectorAll('button')].find((b) => b.textContent?.includes('Descendre'))?.click();
    fixture.detectChanges();
    await soumettre();
    const requete = http.expectOne({ method: 'PUT', url: `${BASE}/q1` });
    const corps = requete.request.body as QuestionnaireRequest;
    expect(corps.version).toBe(3);
    expect(corps.sections[0].questions.map((q) => q.id)).toEqual(['qb', 'qa']);
    requete.flush(existant({ version: 4 }));
    await vi.waitFor(() => {
      fixture.detectChanges();
      expect(racine.querySelector('[role="status"]')?.textContent).toContain('Questionnaire enregistré.');
    });
  });

  it('verrouillé : textes modifiables, type figé, aucun bouton de structure', async () => {
    await afficher('q1', existant({ verrouille: true }));
    expect(racine.textContent).toContain('utilisé par une campagne');
    expect((racine.querySelector('#q-0-0-type') as HTMLSelectElement).disabled).toBe(true);
    expect((racine.querySelector('#q-0-0-libelle') as HTMLInputElement).disabled).toBe(false);
    expect(bouton('Ajouter une question')).toBeUndefined();
    expect(bouton('Retirer la question')).toBeUndefined();
    expect(bouton('Ajouter un choix')).toBeUndefined();
  });

  it('modèle : lecture seule, sans bouton d’enregistrement, avec duplication', async () => {
    await afficher('q1', existant({ modele: true }));
    expect(racine.textContent).toContain('fourni par la plateforme');
    expect(bouton('Enregistrer')).toBeUndefined();
    expect((racine.querySelector('fieldset.tout') as HTMLFieldSetElement).disabled).toBe(true);
    expect(bouton('Dupliquer')).toBeDefined();
  });

  it('affiche l’erreur du serveur', async () => {
    await afficher('q1', existant());
    await soumettre();
    http.expectOne({ method: 'PUT', url: `${BASE}/q1` }).flush(
      { message: 'Ce questionnaire vient d’être modifié par un autre administrateur.' }, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();
    fixture.detectChanges();
    expect(racine.querySelector('[role="alert"]')?.textContent).toContain('un autre administrateur');
  });
});
