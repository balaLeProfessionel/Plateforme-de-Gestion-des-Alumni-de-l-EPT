import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';

import { enqueteEssai } from '../../../core/services/enquetes/enquetes.testing';
import { Enquete } from '../../../core/services/models/enquete.model';
import { RemplirEnquete } from './remplir-enquete';
import { erreurDe, lireNombre, valeursDepuis } from './saisie-enquete';

const URL = '/api/enquetes/c1';

describe('RemplirEnquete', () => {
  let fixture: ComponentFixture<RemplirEnquete>;
  let http: HttpTestingController;

  const afficher = async (enquete: Enquete = enqueteEssai()) => {
    TestBed.configureTestingModule({
      imports: [RemplirEnquete],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: 'c1' }) } } }],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(RemplirEnquete);
    fixture.detectChanges();
    http.expectOne(URL).flush(enquete);
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  };
  const bouton = (racine: HTMLElement, texte: string) =>
    [...racine.querySelectorAll('button')].find((b) => b.textContent?.includes(texte)) as HTMLButtonElement;
  const rafraichir = async () => { await fixture.whenStable(); fixture.detectChanges(); };

  afterEach(() => {
    vi.useRealTimers();
    http.verify();
  });

  it('affiche une section par page et bloque « Suivante » sur une question obligatoire sans réponse', async () => {
    const racine = await afficher();
    expect(racine.querySelector('h2')?.textContent).toContain('Situation');
    expect(racine.textContent).toContain('Section 1 sur 2');
    expect(racine.textContent).not.toContain('Suggestions');

    bouton(racine, 'Suivante').click();
    await rafraichir();
    expect(racine.textContent).toContain('Cette question attend une réponse.');
    expect(racine.textContent).toContain('Section 1 sur 2');

    racine.querySelector<HTMLInputElement>('input[type="radio"][value="emploi"]')!.click();
    await rafraichir();
    bouton(racine, 'Suivante').click();
    await rafraichir();
    expect(racine.textContent).toContain('Section 2 sur 2');
    expect(racine.textContent).toContain('Suggestions');
  });

  it('enregistre le brouillon après une pause de saisie, sans les réponses vides', async () => {
    vi.useFakeTimers();
    const racine = await afficher();
    racine.querySelector<HTMLInputElement>('input[type="radio"][value="recherche"]')!.click();
    fixture.detectChanges();
    await vi.advanceTimersByTimeAsync(1600);
    const requete = http.expectOne({ method: 'PUT', url: `${URL}/brouillon` });
    expect(requete.request.body).toEqual({ reponses: [
      { questionId: 'situation', texte: null, nombre: null, date: null, optionIds: ['recherche'] },
    ] });
    requete.flush(enqueteEssai({ statutReponse: 'EN_COURS' }));
    await vi.advanceTimersByTimeAsync(0);
    fixture.detectChanges();
    expect(racine.textContent).toContain('Brouillon enregistré');
  });

  it('envoie les réponses puis remercie, et montre le refus du serveur sans perdre la saisie', async () => {
    const racine = await afficher(enqueteEssai({
      reponses: [{ questionId: 'situation', texte: null, nombre: null, date: null, optionIds: ['emploi'] }],
    }));
    bouton(racine, 'Suivante').click();
    await rafraichir();
    const idees = racine.querySelector<HTMLTextAreaElement>('textarea')!;
    idees.value = 'Plus de stages';
    idees.dispatchEvent(new Event('input'));
    await rafraichir();

    bouton(racine, 'Envoyer mes réponses').click();
    http.expectOne({ method: 'POST', url: `${URL}/soumettre` })
      .flush({ message: 'Cette enquête est clôturée : les réponses ne sont plus acceptées.' }, { status: 409, statusText: 'Conflict' });
    await rafraichir();
    expect(racine.querySelector('[role="alert"]')?.textContent).toContain('clôturée');
    expect(racine.querySelector('textarea')?.value).toBe('Plus de stages');

    bouton(racine, 'Envoyer mes réponses').click();
    const envoi = http.expectOne({ method: 'POST', url: `${URL}/soumettre` });
    expect(envoi.request.body.reponses).toHaveLength(2);
    envoi.flush(enqueteEssai({ statutReponse: 'SOUMISE', soumiseLe: '2026-12-02T10:00:00Z' }));
    await vi.waitFor(() => {
      fixture.detectChanges();
      expect(racine.textContent).toContain('Merci pour votre réponse');
    });
    http.match(`${URL}/brouillon`).forEach((r) => r.flush(enqueteEssai()));
  });

  it('montre une enquête déjà envoyée ou clôturée sans formulaire', async () => {
    const racine = await afficher(enqueteEssai({ statutCampagne: 'CLOTUREE' }));
    expect(racine.textContent).toContain('Cette enquête est clôturée');
    expect(racine.querySelector('form')).toBeNull();
  });

  it('répond « introuvable » à une personne non invitée', async () => {
    TestBed.configureTestingModule({
      imports: [RemplirEnquete],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: 'c1' }) } } }],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(RemplirEnquete);
    fixture.detectChanges();
    http.expectOne(URL).flush({ message: 'introuvable' }, { status: 404, statusText: 'Not Found' });
    await rafraichir();
    expect(fixture.nativeElement.querySelector('[role="alert"]')?.textContent).toContain('pas invité');
  });
});

describe('saisie d’une enquête', () => {
  const nombre = enqueteEssai().sections[1].questions[0];

  it('lit les nombres à la française et refuse le reste', () => {
    expect(lireNombre('1 250,5')).toBe(1250.5);
    expect(lireNombre('12,345')).toBeNull();
    expect(lireNombre('abc')).toBeNull();
    expect(erreurDe({ questionId: 'salaire', texte: '', nombre: 'dix', date: '', optionIds: [] }, nombre)).toContain('nombre');
    expect(erreurDe({ questionId: 'salaire', texte: '', nombre: '', date: '', optionIds: [] }, nombre)).toBeNull();
  });

  it('n’envoie que le champ correspondant au type de chaque question', () => {
    const questions = enqueteEssai().sections.flatMap((s) => s.questions);
    const valeurs = valeursDepuis([
      { questionId: 'situation', texte: 'ignoré', nombre: '', date: '', optionIds: ['emploi'] },
      { questionId: 'note', texte: '', nombre: '4', date: '', optionIds: [] },
      { questionId: 'salaire', texte: '', nombre: '', date: '', optionIds: [] },
      { questionId: 'idees', texte: '  Bien  ', nombre: '', date: '', optionIds: [] },
    ], questions);
    expect(valeurs).toEqual([
      { questionId: 'situation', texte: null, nombre: null, date: null, optionIds: ['emploi'] },
      { questionId: 'note', texte: null, nombre: 4, date: null, optionIds: [] },
      { questionId: 'idees', texte: 'Bien', nombre: null, date: null, optionIds: [] },
    ]);
  });
});
