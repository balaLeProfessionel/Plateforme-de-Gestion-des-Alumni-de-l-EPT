import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting, TestRequest } from '@angular/common/http/testing';
import { Component, input } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Location } from '@angular/common';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { BehaviorSubject } from 'rxjs';
import { StatistiquesInsertion } from '../../../core/services/models/statistiques.model';
import { Graphique } from '../graphique/graphique';
import { SectionEcole } from '../section-ecole/section-ecole';
import { SectionGenie } from '../section-genie/section-genie';
import { PageStatistiques } from './page-statistiques';

/** ECharts n’est pas chargé dans jsdom : le graphique est remplacé par sa description. */
@Component({ selector: 'app-graphique', template: '<div role="img" [attr.aria-label]="description()"></div>' })
class GraphiqueFactice {
  readonly options = input<unknown>();
  readonly description = input('');
  readonly hauteur = input('');
  readonly largeurMinimale = input<string | null>(null);
  readonly preparer = input<unknown>(null);
}

function statistiques(modif: Partial<StatistiquesInsertion> = {}): StatistiquesInsertion {
  const ligne = { enPoste: 7, enRecherche: 5, enEtudes: null, autre: 0, nonRenseigne: 0, total: 14, tauxInsertion: 0.583 };
  return {
    calculeLe: '2026-11-27T16:00:00Z',
    perimetre: { filieresDirigees: [], employeursVisibles: true, exportAutorise: true },
    synthese: { diplomes: 14, declares: 13, deduits: null, enPoste: 7, enRecherche: 5, enEtudes: null, autre: 0, nonRenseigne: 0, tauxInsertion: 0.583, tauxReponse: 1 },
    parPromotion: [{ cle: '2020', libelle: 'Promotion 2020', ...ligne }],
    parFiliere: [{ cle: 'f1', libelle: 'Génie Civil', ...ligne }, { cle: 'f2', libelle: 'Génie Industriel', ...ligne }],
    parNiveau: [{ cle: 'INGENIEUR', libelle: 'Ingénieur', ...ligne }],
    delai: { base: 7, medianeMois: 7, moyenneMois: 5.4, partAvantDiplome: 0.429, tranches: [] },
    secteurs: [{ cle: 'BTP', libelle: 'BTP et construction', nombre: 7 }],
    pays: [{ cle: 'SN', libelle: 'Sénégal', nombre: 7 }],
    zones: { senegal: 7, afrique: 0, horsAfrique: 0, inconnu: 0 },
    employeurs: [{ cle: 'o1', libelle: 'Bâtisseurs', nombre: 7 }],
    pariteParPromotion: [{ cle: '2020', libelle: 'Promotion 2020', femmes: 6, hommes: 6, nonRenseigne: null, partFemmes: 0.5 }],
    contrats: [{ cle: 'CDI', libelle: 'CDI', nombre: 6 }],
    typesOrganisme: [{ cle: 'ENTREPRISE', libelle: 'Entreprise', nombre: 7 }],
    contratsParSecteur: [{ cle: 'BTP', libelle: 'BTP et construction', total: 7, contrats: [{ cle: 'CDI', libelle: 'CDI', nombre: 6 }] }],
    nationalitesDiplomes: { total: 14, renseignees: 13, nombre: 3, senegal: 10, partEtrangers: 0.231, repartition: [
      { cle: 'SN', libelle: 'Sénégal', nombre: 10 }, { cle: 'ML', libelle: 'Mali', nombre: 2 }, { cle: 'GN', libelle: 'Guinée', nombre: 1 }] },
    nationalitesEtudiants: { total: 0, renseignees: 0, nombre: 0, senegal: 0, partEtrangers: null, repartition: [] },
    ...modif,
  };
}

describe('PageStatistiques', () => {
  let fixture: ComponentFixture<PageStatistiques>;
  let http: HttpTestingController;
  let parametres: BehaviorSubject<ReturnType<typeof convertToParamMap>>;
  let ecrireUrl: ReturnType<typeof vi.fn>;

  beforeEach(async () => {
    parametres = new BehaviorSubject(convertToParamMap({}));
    await TestBed.configureTestingModule({
      imports: [PageStatistiques],
      providers: [
        provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
        { provide: ActivatedRoute, useValue: { queryParamMap: parametres } },
      ],
    })
      .overrideComponent(SectionEcole, { remove: { imports: [Graphique] }, add: { imports: [GraphiqueFactice] } })
      .overrideComponent(SectionGenie, { remove: { imports: [Graphique] }, add: { imports: [GraphiqueFactice] } })
      .compileComponents();
    http = TestBed.inject(HttpTestingController);
    ecrireUrl = vi.spyOn(TestBed.inject(Location), 'replaceState');
  });

  afterEach(() => http.verify());

  const requete = (filiere: string | null): TestRequest =>
    http.expectOne((r) => r.url === '/api/statistiques/insertion' && r.params.get('filiere') === filiere);
  const texte = () => (fixture.nativeElement as HTMLElement).textContent ?? '';

  async function stable() {
    await fixture.whenStable();
    fixture.detectChanges();
  }

  async function charger(ecole: StatistiquesInsertion, params: Record<string, string> = {}) {
    parametres.next(convertToParamMap(params));
    fixture = TestBed.createComponent(PageStatistiques);
    fixture.detectChanges();
    const demandeEcole = requete(null);
    demandeEcole.flush(ecole);
    await stable();
    return demandeEcole.request;
  }

  it('charge l’école puis le premier génie, avec les filtres de l’URL', async () => {
    const demande = await charger(statistiques(), { promotion: '2020', diplome: 'MASTER' });
    expect(demande.params.get('promotion')).toBe('2020');
    expect(demande.params.get('diplome')).toBe('MASTER');

    // Le génie a ses propres filtres : ceux de l’école ne s’y appliquent pas.
    const genie = requete('f1');
    expect(genie.request.params.get('diplome')).toBeNull();
    genie.flush(statistiques({ synthese: { ...statistiques().synthese, tauxInsertion: 0.8 } }));
    await stable();

    expect(texte()).toContain('L’école');
    expect(texte()).not.toContain('Les secteurs de chaque génie');
    expect(fixture.nativeElement.querySelector('[aria-label^="Anneau de la part des diplômés en poste"]')).not.toBeNull();
    expect(texte()).toContain('Contrats par secteur');
    expect(texte()).toMatch(/80\s%/);
    expect(texte()).toMatch(/École \(Master, 2020\) : 58\s%/);
    expect(fixture.nativeElement.querySelector('.cycles [aria-pressed="true"]')?.textContent).toContain('Master');
  });

  it('change de génie sans navigation (la page ne remonte pas) et l’écrit dans l’URL', async () => {
    await charger(statistiques());
    requete('f1').flush(statistiques());
    await stable();

    (fixture.nativeElement.querySelectorAll('.choix-genie button')[1] as HTMLButtonElement).click();
    await stable();
    expect(ecrireUrl).toHaveBeenLastCalledWith(expect.any(String), 'genie=f2');
    requete('f2').flush(statistiques());
    await stable();
    expect(fixture.nativeElement.querySelector('.choix-genie [aria-pressed="true"]')?.textContent).toContain('Génie Industriel');

    // Cycle de l’école : seule l’école est rechargée.
    const [cyclesEcole, cyclesGenie] = fixture.nativeElement.querySelectorAll('.cycles') as NodeListOf<HTMLElement>;
    (cyclesEcole.querySelectorAll('button')[2] as HTMLButtonElement).click();
    await stable();
    expect(ecrireUrl).toHaveBeenLastCalledWith(expect.any(String), 'diplome=MASTER&genie=f2');
    requete(null).flush(statistiques());
    await stable();
    http.expectNone((r) => r.params.get('filiere') === 'f2');

    // Cycle du génie : seul le génie est rechargé, avec son propre cycle.
    (cyclesGenie.querySelectorAll('button')[3] as HTMLButtonElement).click();
    await stable();
    expect(ecrireUrl).toHaveBeenLastCalledWith(expect.any(String), 'diplome=MASTER&genie=f2&cycleGenie=DOCTORAT');
    expect(requete('f2').request.params.get('diplome')).toBe('DOCTORAT');
    http.expectNone((r) => r.params.get('filiere') === null);
  });

  it('ouvre la page sur le génie du chef de département, sans employeurs pour un enseignant', async () => {
    const perimetre = { filieresDirigees: ['f2'], employeursVisibles: false, exportAutorise: false };
    await charger(statistiques({ perimetre, employeurs: [] }));
    requete('f2').flush(statistiques({ perimetre, employeurs: [] }));
    await stable();

    expect(fixture.nativeElement.querySelector('.choix-genie [aria-pressed="true"]')?.textContent).toContain('Génie Industriel');
    expect(texte()).not.toContain('Premiers employeurs');
  });

  it('exporte le génie en Excel avec ses propres filtres, et montre les boutons seulement à l’administration', async () => {
    await charger(statistiques());
    requete('f1').flush(statistiques());
    await stable();
    const creerUrl = vi.fn(() => 'blob:fichier');
    URL.createObjectURL = creerUrl;
    URL.revokeObjectURL = vi.fn();
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => undefined);

    const [, exportGenie] = fixture.nativeElement.querySelectorAll('.export') as NodeListOf<HTMLElement>;
    (exportGenie.querySelector('button') as HTMLButtonElement).click();
    const demande = http.expectOne((r) => r.url === '/api/statistiques/insertion/export.xlsx');
    expect(demande.request.params.get('filiere')).toBe('f1');
    demande.flush(new Blob(['x']), { headers: { 'Content-Disposition': "attachment; filename*=UTF-8''stats_genie-civil.xlsx" } });
    await stable();
    expect(creerUrl).toHaveBeenCalled();

    const perimetre = { filieresDirigees: [], employeursVisibles: false, exportAutorise: false };
    await charger(statistiques({ perimetre }));
    requete('f1').flush(statistiques({ perimetre }));
    await stable();
    expect(fixture.nativeElement.querySelector('.export')).toBeNull();
  });

  it('signale l’absence de diplômé', async () => {
    await charger(statistiques({ synthese: { ...statistiques().synthese, diplomes: 0 }, parFiliere: [] }));
    expect(texte()).toContain('Aucun diplômé pour ces critères');
    // Les filtres restent là pour revenir en arrière.
    expect(fixture.nativeElement.querySelector('.cycles')).not.toBeNull();
  });

  it('affiche le message d’erreur du serveur', async () => {
    parametres.next(convertToParamMap({}));
    fixture = TestBed.createComponent(PageStatistiques);
    fixture.detectChanges();
    requete(null).flush({ message: 'Réservé à l’administration.' }, { status: 403, statusText: 'Forbidden' });
    await stable();

    expect(fixture.nativeElement.querySelector('[role="alert"]')?.textContent).toContain('Réservé à l’administration.');
  });
});
