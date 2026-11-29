import { Component, computed, input, viewChildren } from '@angular/core';
import { NationalitesStatistiques } from '../../../core/services/models/statistiques.model';
import {
  CATEGORIES_SITUATION, CompteStatistique, DiplomeStatistiques, LIBELLES_CATEGORIE, LIBELLES_CYCLE, RepartitionInsertion,
  StatistiquesInsertion,
} from '../../../core/services/models/statistiques.model';
import { BarreSituation } from '../barre-situation/barre-situation';
import { effectif, nomPays, pourcentage } from '../format';
import { Graphique } from '../graphique/graphique';
import { GraphiqueExporte } from '../../../core/services/statistiques/statistiques';
import { Indicateurs } from '../indicateurs/indicateurs';
import {
  optionsAnneau, optionsClassement, optionsContratsParSecteur, optionsDelai, optionsParite, optionsRepartition,
   secteursPourAnneau,
  LARGEUR_PROMOTION_PARITE_REM,
} from '../options-graphiques';
import { TableauDonnees } from '../tableau-donnees/tableau-donnees';

const NOMBRE_PAYS = 8;

/** Statistiques d’un génie, chaque chiffre clé rappelant celui de l’école. */
@Component({
  selector: 'app-section-genie',
  imports: [BarreSituation, Graphique, Indicateurs, TableauDonnees],
  templateUrl: './section-genie.html',
  styleUrl: '../sections.scss',
})
export class SectionGenie {
  private readonly dessins = viewChildren(Graphique);

  /** Les graphiques affichés, dans l’ordre de la page, en images pour le rapport PDF. */
  async graphiques(): Promise<GraphiqueExporte[]> {
    const images = await Promise.all(this.dessins().map(async (g) => ({ titre: g.titre(), image: await g.imagePng().catch(() => null) })));
    return images.filter((g): g is GraphiqueExporte => g.image !== null);
  }

  readonly stats = input.required<StatistiquesInsertion>();
  readonly ecole = input.required<StatistiquesInsertion>();
  readonly nom = input.required<string>();
  /** À quoi se rapporte la référence : « École (tous cycles) », « École (Master, 2020) »… */
  readonly libelleReference = input('École');
  readonly couleur = input('#1565A0');

  protected readonly effectif = effectif;
  protected readonly vide = computed(() => this.stats().synthese.diplomes === 0);

  /** Les lignes par cycle, libellées comme les boutons. */
  private readonly niveaux = computed<RepartitionInsertion[]>(() => this.stats().parNiveau.map((l) =>
    ({ ...l, libelle: LIBELLES_CYCLE[l.cle as DiplomeStatistiques] ?? l.libelle })));

  protected readonly optionsParite = computed(() => optionsParite(this.stats().pariteParPromotion));
  protected readonly largeurParite = computed(() => `${this.stats().pariteParPromotion.length * LARGEUR_PROMOTION_PARITE_REM + 4}rem`);
  protected readonly optionsDelai = computed(() => optionsDelai(this.stats().delai.tranches));
  protected readonly optionsSecteurs = computed(() => {
    const { comptes, couleurs } = secteursPourAnneau(this.stats().secteurs);
    return optionsAnneau(comptes, couleurs, this.stats().synthese.enPoste, 'en poste');
  });
  protected readonly optionsContratsSecteur = computed(() => optionsContratsParSecteur(this.stats().contratsParSecteur));
  protected readonly hauteurContratsSecteur = computed(() => `${Math.max(10, this.stats().contratsParSecteur.length * 2.6 + 5)}rem`);
  protected readonly optionsPays = computed(() => optionsClassement(this.stats().pays.slice(0, NOMBRE_PAYS)
    .map((p) => ({ ...p, libelle: nomPays(p.cle) })), this.couleur()));
  protected readonly optionsNiveaux = computed(() => optionsRepartition(this.niveaux()));
  protected readonly hauteurNiveaux = computed(() => `${Math.max(10, this.niveaux().length * 3.4 + 4)}rem`);
  protected readonly optionsEmployeurs = computed(() => optionsClassement(this.stats().employeurs, '#A9782F'));

  protected readonly colonnesRepartition = ['', ...CATEGORIES_SITUATION.map((c) => LIBELLES_CATEGORIE[c]), 'Total', 'Taux d’insertion'];
  protected readonly tableParite = computed(() => this.stats().pariteParPromotion.map((l) => [l.libelle,
    this.effectif(l.femmes), this.effectif(l.hommes), this.effectif(l.nonRenseigne), pourcentage(l.partFemmes)]));
  protected readonly tableNiveaux = computed(() => this.repartition(this.niveaux()));
  protected readonly tableDelai = computed(() => this.comptes(this.stats().delai.tranches));
  protected readonly tableSecteurs = computed(() => this.comptes(this.stats().secteurs));
  protected readonly tableContratsSecteur = computed(() => this.stats().contratsParSecteur.map((s) =>
    [s.libelle, this.effectif(s.total), s.contrats.map((c) => `${c.libelle} ${this.effectif(c.nombre)}`).join(' · ')]));
  protected readonly tablePays = computed(() => this.stats().pays.map((p) => [nomPays(p.cle), this.effectif(p.nombre)]));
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

  private repartition(lignes: readonly RepartitionInsertion[]): string[][] {
    return lignes.map((l) => [l.libelle, ...CATEGORIES_SITUATION.map((c) => this.effectif(l[c])), this.effectif(l.total), pourcentage(l.tauxInsertion)]);
  }

  private comptes(comptes: readonly CompteStatistique[]): string[][] {
    return comptes.map((c) => [c.libelle, this.effectif(c.nombre)]);
  }
}
