import { Component, computed, input, viewChildren } from '@angular/core';
import { NationalitesStatistiques } from '../../../core/services/models/statistiques.model';
import {
  CATEGORIES_SITUATION, CompteStatistique, LIBELLES_CATEGORIE, LIBELLES_CYCLE, DiplomeStatistiques, RepartitionInsertion,
  StatistiquesInsertion,
} from '../../../core/services/models/statistiques.model';
import { BarreSituation } from '../barre-situation/barre-situation';
import { effectif, nomPays, pourcentage } from '../format';
import { Graphique } from '../graphique/graphique';
import { GraphiqueExporte } from '../../../core/services/statistiques/statistiques';
import { enregistrerCarteMonde } from '../graphique/echarts';
import { Indicateurs } from '../indicateurs/indicateurs';
import {
  COULEURS_GENIES, optionsAnneau, optionsCarte, optionsClassement, optionsContratsParSecteur, optionsDelai, optionsParite,
  optionsRepartition, 
  LARGEUR_PROMOTION_PARITE_REM,
} from '../options-graphiques';
import { TableauDonnees } from '../tableau-donnees/tableau-donnees';

const total = (lignes: readonly RepartitionInsertion[], libelle: (l: RepartitionInsertion) => string): CompteStatistique[] =>
  lignes.map((l) => ({ cle: l.cle, libelle: libelle(l), nombre: l.total }));

/** Statistiques de toute l’école : chiffres clés, parts des génies et des cycles, parité, insertion, emploi. */
@Component({
  selector: 'app-section-ecole',
  imports: [BarreSituation, Graphique, Indicateurs, TableauDonnees],
  templateUrl: './section-ecole.html',
  styleUrl: '../sections.scss',
})
export class SectionEcole {
  private readonly dessins = viewChildren(Graphique);

  /** Les graphiques affichés, dans l’ordre de la page, en images pour le rapport PDF. */
  async graphiques(): Promise<GraphiqueExporte[]> {
    const images = await Promise.all(this.dessins().map(async (g) => ({ titre: g.titre(), image: await g.imagePng().catch(() => null) })));
    return images.filter((g): g is GraphiqueExporte => g.image !== null);
  }

  readonly stats = input.required<StatistiquesInsertion>();
  /** Couleur fixe de chaque génie, partagée avec la section du génie. */
  readonly couleurs = input.required<Map<string, string>>();

  protected readonly preparerCarte = enregistrerCarteMonde;
  protected readonly effectif = effectif;

  private readonly genies = computed(() => total(this.stats().parFiliere, (l) => l.libelle));
  private readonly cycles = computed(() =>
    total(this.stats().parNiveau, (l) => LIBELLES_CYCLE[l.cle as DiplomeStatistiques] ?? l.libelle));
  private readonly couleursCycles = computed(() => new Map(this.cycles().map((c, i) => [c.libelle, COULEURS_GENIES[i] ?? '#9AA7B1'])));

  protected readonly optionsGenies = computed(() => optionsAnneau(this.genies(), this.couleurs(), this.stats().synthese.diplomes));
  protected readonly optionsCycles = computed(() => optionsAnneau(this.cycles(), this.couleursCycles(), this.stats().synthese.diplomes));
  protected readonly optionsComparaison = computed(() => optionsRepartition(this.stats().parFiliere));
  protected readonly hauteurComparaison = computed(() => `${Math.max(12, this.stats().parFiliere.length * 3.4 + 4)}rem`);
  protected readonly optionsParite = computed(() => optionsParite(this.stats().pariteParPromotion));
  protected readonly largeurParite = computed(() => `${this.stats().pariteParPromotion.length * LARGEUR_PROMOTION_PARITE_REM + 4}rem`);
  protected readonly optionsDelai = computed(() => optionsDelai(this.stats().delai.tranches));
  protected readonly optionsCarte = computed(() => optionsCarte(this.stats().pays));
  protected readonly optionsContrats = computed(() => optionsClassement(this.stats().contrats));
  protected readonly optionsTypes = computed(() => optionsClassement(this.stats().typesOrganisme));
  protected readonly optionsContratsSecteur = computed(() => optionsContratsParSecteur(this.stats().contratsParSecteur));
  protected readonly hauteurContratsSecteur = computed(() => `${Math.max(10, this.stats().contratsParSecteur.length * 2.6 + 5)}rem`);
  protected readonly optionsEmployeurs = computed(() => optionsClassement(this.stats().employeurs, '#A9782F'));

  protected readonly colonnesRepartition = ['', ...CATEGORIES_SITUATION.map((c) => LIBELLES_CATEGORIE[c]), 'Total', 'Taux d’insertion'];
  protected readonly tableGenies = computed(() => this.parts(this.genies()));
  protected readonly tableCycles = computed(() => this.parts(this.cycles()));
  protected readonly tableComparaison = computed(() => this.repartition(this.stats().parFiliere));
  protected readonly tableParite = computed(() => this.stats().pariteParPromotion.map((l) => [l.libelle,
    this.effectif(l.femmes), this.effectif(l.hommes), this.effectif(l.nonRenseigne), pourcentage(l.partFemmes)]));
  protected readonly tableDelai = computed(() => this.comptes(this.stats().delai.tranches));
  protected readonly tablePays = computed(() => this.stats().pays.map((p) => [nomPays(p.cle), this.effectif(p.nombre)]));
  protected readonly tableContrats = computed(() => this.comptes(this.stats().contrats));
  protected readonly tableTypes = computed(() => this.comptes(this.stats().typesOrganisme));
  protected readonly tableContratsSecteur = computed(() => this.stats().contratsParSecteur.map((s) =>
    [s.libelle, this.effectif(s.total), s.contrats.map((c) => `${c.libelle} ${this.effectif(c.nombre)}`).join(' · ')]));
  protected readonly tableEmployeurs = computed(() => this.comptes(this.stats().employeurs));
  protected readonly optionsNationalitesDiplomes = computed(() =>
    optionsClassement(this.stats().nationalitesDiplomes.repartition, undefined, 'diplômés'));
  protected readonly optionsNationalitesEtudiants = computed(() =>
    optionsClassement(this.stats().nationalitesEtudiants.repartition, undefined, 'étudiants'));
  protected readonly tableNationalitesDiplomes = computed(() => this.comptes(this.stats().nationalitesDiplomes.repartition));
  protected readonly tableNationalitesEtudiants = computed(() => this.comptes(this.stats().nationalitesEtudiants.repartition));
  protected readonly pourcentage = pourcentage;

  /** Une barre de 14 px et sa marge par nationalité. */
  protected hauteurNationalites(n: NationalitesStatistiques): string {
    return `${Math.max(6, n.repartition.length * 2 + 1)}rem`;
  }

  private parts(comptes: readonly CompteStatistique[]): string[][] {
    const somme = comptes.reduce((n, c) => n + (c.nombre ?? 0), 0);
    return comptes.map((c) => [c.libelle, this.effectif(c.nombre), c.nombre === null || !somme ? '—' : pourcentage(c.nombre / somme)]);
  }

  private repartition(lignes: readonly RepartitionInsertion[]): string[][] {
    return lignes.map((l) => [l.libelle, ...CATEGORIES_SITUATION.map((c) => this.effectif(l[c])), this.effectif(l.total), pourcentage(l.tauxInsertion)]);
  }

  private comptes(comptes: readonly CompteStatistique[]): string[][] {
    return comptes.map((c) => [c.libelle, this.effectif(c.nombre)]);
  }
}
