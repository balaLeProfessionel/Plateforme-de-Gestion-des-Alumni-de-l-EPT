/**
 * Miroir de StatistiquesInsertionResponse (épic A9). Les effectifs sont exacts ; un taux `null` a une base vide.
 * Les taux sont des fractions de 0 à 1.
 */
export interface StatistiquesInsertion {
  calculeLe: string;
  perimetre: PerimetreStatistiques;
  synthese: SyntheseInsertion;
  parPromotion: RepartitionInsertion[];
  parFiliere: RepartitionInsertion[];
  parNiveau: RepartitionInsertion[];
  delai: DelaiPremierEmploi;
  secteurs: CompteStatistique[];
  pays: CompteStatistique[];
  zones: ZonesInsertion;
  employeurs: CompteStatistique[];
  pariteParPromotion: PariteInsertion[];
  contrats: CompteStatistique[];
  typesOrganisme: CompteStatistique[];
  contratsParSecteur: ContratsDuSecteur[];
  /** Diplômés retenus par les filtres. */
  nationalitesDiplomes: NationalitesStatistiques;
  /** Étudiants actuels, filtrés par génie seulement. */
  nationalitesEtudiants: NationalitesStatistiques;
}

/** repartition : les dix nationalités les plus fréquentes, puis « Autres nationalités ». */
export interface NationalitesStatistiques {
  total: number;
  renseignees: number;
  nombre: number;
  senegal: number;
  partEtrangers: number | null;
  repartition: CompteStatistique[];
}

/** Contrats des diplômés en poste dans un secteur ; total = diplômés en poste dans ce secteur. */
export interface ContratsDuSecteur {
  cle: string;
  libelle: string;
  total: number | null;
  contrats: CompteStatistique[];
}

/** partFemmes = femmes / (femmes + hommes) ; les genres non renseignés n’y entrent pas. */
export interface PariteInsertion {
  cle: string;
  libelle: string;
  femmes: number | null;
  hommes: number | null;
  nonRenseigne: number | null;
  partFemmes: number | null;
}

export interface PerimetreStatistiques {
  /** Génies dont le lecteur est chef de département : la page s’ouvre sur le premier. */
  filieresDirigees: string[];
  employeursVisibles: boolean;
  exportAutorise: boolean;
}

export interface SyntheseInsertion {
  diplomes: number | null;
  declares: number | null;
  deduits: number | null;
  enPoste: number | null;
  enRecherche: number | null;
  enEtudes: number | null;
  autre: number | null;
  nonRenseigne: number | null;
  tauxInsertion: number | null;
  tauxReponse: number | null;
}

export interface RepartitionInsertion {
  cle: string;
  libelle: string;
  enPoste: number | null;
  enRecherche: number | null;
  enEtudes: number | null;
  autre: number | null;
  nonRenseigne: number | null;
  total: number | null;
  tauxInsertion: number | null;
}

export interface DelaiPremierEmploi {
  base: number | null;
  medianeMois: number | null;
  moyenneMois: number | null;
  partAvantDiplome: number | null;
  tranches: CompteStatistique[];
}

export interface CompteStatistique {
  cle: string;
  libelle: string;
  nombre: number | null;
}

export interface ZonesInsertion {
  senegal: number | null;
  afrique: number | null;
  horsAfrique: number | null;
  inconnu: number | null;
}

export type DiplomeStatistiques = 'INGENIEUR' | 'LICENCE' | 'MASTER' | 'MASTERE' | 'DOCTORAT';

/** Libellés des cycles (diplômes), dans l’ordre des boutons. */
export const LIBELLES_CYCLE: Record<DiplomeStatistiques, string> = {
  INGENIEUR: 'Ingénieur', MASTER: 'Master', DOCTORAT: 'Doctorat', LICENCE: 'Licence', MASTERE: 'Mastère',
};

export interface CriteresStatistiques {
  filiere: string | null;
  promotion: number | null;
  diplome: DiplomeStatistiques | null;
}

/** Les catégories de situation, dans l’ordre des piles. */
export const CATEGORIES_SITUATION = ['enPoste', 'enRecherche', 'enEtudes', 'autre', 'nonRenseigne'] as const;
export type CategorieSituation = (typeof CATEGORIES_SITUATION)[number];

export const LIBELLES_CATEGORIE: Record<CategorieSituation, string> = {
  enPoste: 'En poste',
  enRecherche: 'En recherche d’emploi',
  enEtudes: 'En études',
  autre: 'Autre',
  nonRenseigne: 'Non renseigné',
};

/** Miroir de SituationMembreResponse : l’encart « Où en êtes-vous ? » du membre connecté. */
export interface SituationMembre {
  situation: string | null;
  declareeLe: string | null;
  /** Le parcours contient un poste hors stage en cours. */
  posteEnCours: boolean;
  /** L’encart doit s’afficher : alumni sans situation récente (plus d’un an) et sans report. */
  aDemander: boolean;
}
