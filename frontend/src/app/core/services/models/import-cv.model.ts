// Miroirs TypeScript des DTO du backend (package cv).

export type StatutImportCv = 'EN_COURS' | 'PRET' | 'ECHEC' | 'VALIDE' | 'ABANDONNE';

export interface DisponibiliteImportCv {
  disponible: boolean;
  imagesAcceptees: boolean;
  /** Nom du service qui lira le CV, montré dans le consentement. */
  fournisseur: string | null;
  fichiersMax: number;
  tailleMaxOctets: number;
}

/** Les dates extraites sont « AAAA-MM », ou « AAAA » quand le CV ne donne pas le mois. */
export interface IdentiteExtraite {
  prenom: string | null;
  nom: string | null;
  telephone: string | null;
  villeResidence: string | null;
  paysResidence: string | null;
  posteActuel: string | null;
  bio: string | null;
  lienLinkedin: string | null;
  lienPortfolio: string | null;
}

export interface FormationExtraite {
  libelle: string;
  etablissement: string | null;
  typeFormation: string | null;
  dateDebut: string | null;
  dateFin: string | null;
  enCours: boolean | null;
  description: string | null;
}

export interface ExperienceExtraite {
  poste: string;
  organisme: string | null;
  typeContrat: string | null;
  dateDebut: string | null;
  dateFin: string | null;
  enCours: boolean | null;
  estStage: boolean | null;
  description: string | null;
}

export interface LangueExtraite {
  code: string;
  niveau: string | null;
}

export interface ProfilExtrait {
  identite: IdentiteExtraite;
  formations: FormationExtraite[];
  experiences: ExperienceExtraite[];
  competences: string[];
  langues: LangueExtraite[];
}

export interface ImportCv {
  id: string;
  statut: StatutImportCv;
  typeSource: 'TEXTE' | 'IMAGES';
  message: string | null;
  profil: ProfilExtrait | null;
  expireLe: string | null;
}

// --- Mise à jour du profil avec un nouveau CV ---

/** NOUVEAU : absent du profil ; MODIFIE : déjà présent, mais le CV dit autre chose. */
export type NatureDifference = 'NOUVEAU' | 'MODIFIE';

export type ChampIdentiteCv =
  | 'bio' | 'villeResidence' | 'paysResidence' | 'posteActuel' | 'lienLinkedin' | 'lienPortfolio' | 'telephone';

export interface ChampIdentiteDifferent {
  cle: string;
  champ: ChampIdentiteCv;
  actuel: string | null;
  propose: string;
}

export type ChampParcoursCv = 'libelle' | 'poste' | 'typeFormation' | 'typeContrat' | 'dateDebut' | 'dateFin' | 'description';

/** Dates « AAAA-MM » ou « AAAA » ; une date de fin absente signifie « en cours ». */
export interface ChangementCv {
  champ: ChampParcoursCv;
  actuel: string | null;
  propose: string | null;
}

export interface FormationDifferente {
  cle: string;
  nature: NatureDifference;
  existanteId: string | null;
  organismeActuel: string | null;
  propose: FormationExtraite;
  changements: ChangementCv[];
}

export interface ExperienceDifferente {
  cle: string;
  nature: NatureDifference;
  existanteId: string | null;
  organismeActuel: string | null;
  propose: ExperienceExtraite;
  changements: ChangementCv[];
}

export interface CompetenceNouvelle {
  cle: string;
  libelle: string;
}

export interface LangueProposee {
  cle: string;
  nature: NatureDifference;
  code: string;
  niveauActuel: string | null;
  niveauPropose: string;
}

export interface DifferencesCv {
  importId: string;
  identite: ChampIdentiteDifferent[];
  formations: FormationDifferente[];
  experiences: ExperienceDifferente[];
  competences: CompetenceNouvelle[];
  langues: LangueProposee[];
}
