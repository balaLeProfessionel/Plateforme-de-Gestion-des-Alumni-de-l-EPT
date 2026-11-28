import { DatePipe, Location } from '@angular/common';
import { HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Component, computed, DestroyRef, inject, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { ActivatedRoute, ParamMap } from '@angular/router';
import { catchError, distinctUntilChanged, filter, firstValueFrom, map, Observable, of, switchMap, tap } from 'rxjs';
import {
  DiplomeStatistiques, LIBELLES_CYCLE, StatistiquesInsertion,
} from '../../../core/services/models/statistiques.model';
import { StatistiquesService } from '../../../core/services/statistiques/statistiques';
import { FiltresStatistiques } from '../filtres-statistiques/filtres-statistiques';
import { couleursDesGenies } from '../options-graphiques';
import { SectionEcole } from '../section-ecole/section-ecole';
import { SectionGenie } from '../section-genie/section-genie';

const CYCLES_DE_BASE: readonly DiplomeStatistiques[] = ['INGENIEUR', 'MASTER', 'DOCTORAT'];
const TOUS_LES_CYCLES = Object.keys(LIBELLES_CYCLE) as DiplomeStatistiques[];
const MESSAGE_ERREUR = 'Impossible de charger les statistiques. Réessayez plus tard.';

/** Filtres d’une section : l’école et le génie ont chacun les leurs. */
interface Filtres { diplome: DiplomeStatistiques | null; promotion: number | null }
interface Criteres { ecole: Filtres; genie: string | null; filtresGenie: Filtres }
interface Resultat { stats: StatistiquesInsertion | null; erreur: string | null }

/** Nom proposé par le serveur (Content-Disposition), sinon un nom par défaut. */
function nomFichier(disposition: string | null, format: 'excel' | 'pdf'): string {
  const utf8 = disposition?.match(/filename\*=UTF-8''([^;]+)/i)?.[1];
  const simple = disposition?.match(/filename="?([^";]+)"?/i)?.[1];
  return (utf8 ? decodeURIComponent(utf8) : simple) ?? `statistiques-insertion.${format === 'excel' ? 'xlsx' : 'pdf'}`;
}

function telecharger(contenu: Blob, nom: string): void {
  const lien = document.createElement('a');
  lien.href = URL.createObjectURL(contenu);
  lien.download = nom;
  lien.click();
  setTimeout(() => URL.revokeObjectURL(lien.href), 1000);
}

const memesFiltres = (a: Filtres, b: Filtres) => a.diplome === b.diplome && a.promotion === b.promotion;

/** « École (Master, 2020) », ou « École (tous cycles) » : à quoi se rapportent les pastilles du génie. */
function libelleEcole({ diplome, promotion }: Filtres): string {
  const precisions = [diplome ? LIBELLES_CYCLE[diplome] : 'tous cycles', ...(promotion ? [String(promotion)] : [])];
  return `École (${precisions.join(', ')})`;
}

/**
 * Statistiques d’insertion (ALU-43 à ALU-48) : l’école en haut, un génie à la fois en bas, chacun avec ses propres
 * filtres de cycle et de promotion. Tout est dans l’URL ; deux requêtes indépendantes.
 */
@Component({
  selector: 'app-page-statistiques',
  imports: [DatePipe, FiltresStatistiques, SectionEcole, SectionGenie],
  templateUrl: './page-statistiques.html',
  styleUrl: './page-statistiques.scss',
})
export class PageStatistiques {
  private readonly route = inject(ActivatedRoute);
  private readonly location = inject(Location);
  private readonly service = inject(StatistiquesService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly criteres = signal<Criteres>({
    ecole: { diplome: null, promotion: null }, genie: null, filtresGenie: { diplome: null, promotion: null },
  });
  protected readonly ecole = signal<StatistiquesInsertion | null>(null);
  protected readonly erreurEcole = signal<string | null>(null);
  protected readonly chargementEcole = signal(true);
  protected readonly genie = signal<StatistiquesInsertion | null>(null);
  protected readonly erreurGenie = signal<string | null>(null);
  protected readonly chargementGenie = signal(false);

  /** Promotions et cycles connus de l’école sans filtre : ils alimentent les deux jeux de filtres. */
  protected readonly promotions = signal<readonly number[]>([]);
  private readonly cyclesPresents = signal<readonly DiplomeStatistiques[]>([]);
  protected readonly cycles = computed(() => TOUS_LES_CYCLES
    .filter((c) => CYCLES_DE_BASE.includes(c) || this.cyclesPresents().includes(c))
    .map((cle) => ({ cle, libelle: LIBELLES_CYCLE[cle] })));

  /** Les génies ont une liste stable : celle de l’école sans filtre, gardée tant qu’on filtre l’école. */
  private readonly listeGenies = signal<readonly { id: string; nom: string }[]>([]);
  protected readonly genies = this.listeGenies.asReadonly();
  protected readonly couleurs = computed(() => couleursDesGenies(this.genies().map((g) => g.nom)));
  /** Le génie demandé, sinon celui que dirige le lecteur, sinon le premier. */
  protected readonly genieCourant = computed(() => {
    const ids = this.genies().map((g) => g.id);
    const demande = this.criteres().genie;
    if (demande && ids.includes(demande)) return demande;
    return this.ecole()?.perimetre.filieresDirigees.find((id) => ids.includes(id)) ?? ids[0] ?? null;
  });
  protected readonly nomGenie = computed(() => this.genies().find((g) => g.id === this.genieCourant())?.nom ?? '');
  protected readonly libelleReference = computed(() => libelleEcole(this.criteres().ecole));
  protected readonly exportable = computed(() => this.ecole()?.perimetre.exportAutorise ?? false);
  /** Export en cours ou en erreur, par section. */
  protected readonly exportEnCours = signal<{ zone: 'ecole' | 'genie'; format: 'excel' | 'pdf' } | null>(null);
  protected readonly erreurExport = signal<{ zone: 'ecole' | 'genie'; message: string } | null>(null);
  private readonly sectionEcole = viewChild(SectionEcole);
  private readonly sectionGenie = viewChild(SectionGenie);

  constructor() {
    // L’URL n’est lue qu’à l’ouverture (et au retour arrière) : ensuite, la page l’écrit elle-même.
    this.route.queryParamMap.pipe(map((params) => this.criteresDepuis(params)), takeUntilDestroyed())
      .subscribe((criteres) => this.criteres.set(criteres));

    toObservable(computed(() => this.criteres().ecole)).pipe(
      distinctUntilChanged(memesFiltres),
      tap(() => { this.chargementEcole.set(true); this.erreurEcole.set(null); }),
      switchMap((f) => this.charger(null, f)),
      takeUntilDestroyed(this.destroyRef),
    ).subscribe(({ stats, erreur }) => {
      this.erreurEcole.set(erreur);
      if (stats) {
        this.ecole.set(stats);
        const { diplome, promotion } = this.criteres().ecole;
        if (promotion === null) this.promotions.set(stats.parPromotion.map((p) => Number(p.cle)).sort((a, b) => b - a));
        if (diplome === null) this.cyclesPresents.set(stats.parNiveau.map((n) => n.cle as DiplomeStatistiques));
        if ((diplome === null && promotion === null) || this.listeGenies().length === 0) {
          this.listeGenies.set(stats.parFiliere.map((g) => ({ id: g.cle, nom: g.libelle })));
        }
      }
      this.chargementEcole.set(false);
    });

    toObservable(computed(() => ({ genie: this.genieCourant(), filtres: this.criteres().filtresGenie }))).pipe(
      filter((c): c is { genie: string; filtres: Filtres } => c.genie !== null),
      distinctUntilChanged((a, b) => a.genie === b.genie && memesFiltres(a.filtres, b.filtres)),
      tap(() => { this.chargementGenie.set(true); this.erreurGenie.set(null); }),
      switchMap(({ genie, filtres }) => this.charger(genie, filtres)),
      takeUntilDestroyed(this.destroyRef),
    ).subscribe(({ stats, erreur }) => {
      this.erreurGenie.set(erreur);
      if (stats) this.genie.set(stats);
      this.chargementGenie.set(false);
    });
  }

  protected filtrerEcole(changement: Partial<Filtres>): void {
    this.ecrire({ ...this.criteres(), ecole: { ...this.criteres().ecole, ...changement } });
  }

  protected filtrerGenie(changement: Partial<Filtres>): void {
    this.ecrire({ ...this.criteres(), filtresGenie: { ...this.criteres().filtresGenie, ...changement } });
  }

  protected choisirGenie(genie: string): void {
    this.ecrire({ ...this.criteres(), genie });
  }

  protected choisirGenieListe(evenement: Event): void {
    if (evenement.target instanceof HTMLSelectElement) this.choisirGenie(evenement.target.value);
  }

  /** Exporte une section avec ses propres filtres ; le PDF emporte les graphiques tels qu’affichés. */
  protected async exporter(zone: 'ecole' | 'genie', format: 'excel' | 'pdf'): Promise<void> {
    const filtres = zone === 'ecole' ? this.criteres().ecole : this.criteres().filtresGenie;
    const criteres = { filiere: zone === 'ecole' ? null : this.genieCourant(), ...filtres };
    this.exportEnCours.set({ zone, format });
    this.erreurExport.set(null);
    try {
      const reponse = format === 'excel'
        ? await firstValueFrom(this.service.exporterExcel(criteres))
        : await firstValueFrom(this.service.exporterPdf(criteres,
          await (zone === 'ecole' ? this.sectionEcole() : this.sectionGenie())?.graphiques() ?? []));
      if (reponse.body) telecharger(reponse.body, nomFichier(reponse.headers.get('Content-Disposition'), format));
    } catch (erreur) {
      const message = erreur instanceof HttpErrorResponse && erreur.status === 403
        ? 'L’export est réservé à l’administration.' : 'L’export a échoué. Réessayez.';
      this.erreurExport.set({ zone, message });
    } finally {
      this.exportEnCours.set(null);
    }
  }

  private charger(filiere: string | null, { diplome, promotion }: Filtres): Observable<Resultat> {
    return this.service.insertion({ filiere, promotion, diplome }).pipe(
      map((stats): Resultat => ({ stats, erreur: null })),
      catchError((erreur: HttpErrorResponse) => of<Resultat>({ stats: null, erreur: erreur.error?.message ?? MESSAGE_ERREUR })));
  }

  /**
   * Les filtres sont écrits dans l’URL sans navigation : le routeur remonterait sinon en haut de page à chaque
   * changement. Le lien reste partageable et la page relit l’URL à son ouverture.
   */
  private ecrire(criteres: Criteres): void {
    this.criteres.set(criteres);
    const p: Record<string, string> = {};
    if (criteres.ecole.diplome) p['diplome'] = criteres.ecole.diplome;
    if (criteres.ecole.promotion) p['promotion'] = String(criteres.ecole.promotion);
    if (criteres.genie) p['genie'] = criteres.genie;
    if (criteres.filtresGenie.diplome) p['cycleGenie'] = criteres.filtresGenie.diplome;
    if (criteres.filtresGenie.promotion) p['promotionGenie'] = String(criteres.filtresGenie.promotion);
    this.location.replaceState(this.location.path().split('?')[0], new HttpParams({ fromObject: p }).toString());
  }

  private criteresDepuis(params: ParamMap): Criteres {
    const filtres = (cleDiplome: string, clePromotion: string): Filtres => {
      const promotion = Number(params.get(clePromotion));
      const diplome = params.get(cleDiplome) as DiplomeStatistiques | null;
      return {
        promotion: Number.isInteger(promotion) && promotion > 1900 ? promotion : null,
        diplome: diplome && TOUS_LES_CYCLES.includes(diplome) ? diplome : null,
      };
    };
    return { ecole: filtres('diplome', 'promotion'), genie: params.get('genie') || null, filtresGenie: filtres('cycleGenie', 'promotionGenie') };
  }
}
