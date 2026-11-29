// Miroirs TypeScript des DTO du backend (package parcours et utilisateur).
import { Langue } from './competences.model';

// Les enums sont typees en unions litterales : le compilateur refuse alors
// toute valeur hors liste, y compris dans les <option> des <select>.

export type TypeFormation = 'DIPLOMANTE' | 'CERTIFICATION' | 'SEMINAIRE' | 'AUTRE';

export type TypeContrat = 'CDI' | 'CDD' | 'STAGE' | 'FREELANCE' | 'FONCTION_PUBLIQUE';

export type SituationActuelle = 'EN_POSTE' | 'EN_RECHERCHE' | 'EN_ETUDES' | 'ENTREPRENEUR' | 'AUTRE';

// ===== Infos personnelles : GET / PATCH /api/profil/me =====

export interface Profil {
  id: string;
  nom: string;
  prenom: string;
  email: string;
  role: string;
  statutCompte: string;
  bio: string | null;
  villeResidence: string | null;
  posteActuel: string | null;
  lienLinkedin: string | null;
  lienPortfolio: string | null;
  urlPhoto: string | null;
  telephone: string | null;
  dateNaissance: string | null; // format ISO yyyy-MM-dd
  filiere: string | null;
  /** Code de la classe, pour un étudiant (voir LIBELLES_CLASSE). */
  classe: string | null;
  anneeSortie: number | null;
  recherchePublique: boolean;
  situationActuelle: SituationActuelle | null;
  /** Code pays ISO 3166-1 alpha-2 (SN, FR…). */
  paysResidence: string | null;
  /** Privé : renvoyé au seul titulaire, pour les statistiques de parité. */
  genre?: Genre | null;
  /** Code pays ISO 3166-1 alpha-2 ; privé comme le genre, pour les statistiques. */
  nationalite?: string | null;
}

export interface ProfilPublic {
  id: string;
  nom: string;
  prenom: string;
  role: string;
  statutCompte: string;
  bio: string | null;
  villeResidence: string | null;
  posteActuel: string | null;
  lienLinkedin: string | null;
  lienPortfolio: string | null;
  urlPhoto: string | null;
  filiere: string | null;
  classe: string | null;
  anneeSortie: number | null;
  experiences: Experience[];
  formations: Formation[];
  situationActuelle: SituationActuelle | null;
  paysResidence: string | null;
  competences: string[];
  langues: Langue[];
}

// Le backend fait une mise a jour partielle : tous les champs sont optionnels.
export interface ProfilRequest {
  nom?: string;
  prenom?: string;
  bio?: string;
  villeResidence?: string;
  posteActuel?: string;
  lienLinkedin?: string;
  lienPortfolio?: string;
  telephone?: string;
  dateNaissance?: string;
  effacerDateNaissance?: boolean;
  // Chaine vide : efface la valeur
  situationActuelle?: SituationActuelle | '';
  paysResidence?: string;
  // Chaine vide : efface la valeur
  genre?: Genre | '';
  // Obligatoire : une chaine vide ne l'efface pas
  nationalite?: string;
}

/** Genre déclaré, facultatif et privé : seulement pour les statistiques de parité. */
export type Genre = 'FEMME' | 'HOMME';
export const GENRES: readonly { valeur: Genre; libelle: string }[] = [
  { valeur: 'FEMME', libelle: 'Femme' },
  { valeur: 'HOMME', libelle: 'Homme' },
];

// ===== Lien vers un organisme, partage par les experiences et les formations =====
// L'utilisateur choisit un organisme existant (organismeId) OU saisit un nom
// libre (nomNouvelOrganisme) que le backend cree ou reutilise.
export interface LienOrganisme {
  organismeId?: string;
  nomNouvelOrganisme?: string;
}

// ===== Experiences professionnelles : /api/experiences =====

export interface Experience {
  id: string;
  poste: string;
  description: string | null;
  typeContrat: TypeContrat;
  dateDebut: string;
  dateFin: string | null;
  estStage: boolean;
  enCours: boolean;
  organismeId: string;
  nomOrganisme: string;
  etablissementEpt: boolean;
}

export interface ExperienceRequest extends LienOrganisme {
  poste: string;
  description?: string | null;
  typeContrat: TypeContrat;
  dateDebut: string;
  dateFin?: string | null;
  estStage: boolean;
}

// ===== Formations : /api/formations =====

export interface Formation {
  id: string;
  libelle: string;
  description: string | null;
  typeFormation: TypeFormation;
  dateDebut: string;
  dateFin: string | null;
  estStage: boolean;
  enCours: boolean;
  organismeId: string;
  nomOrganisme: string;
  etablissementEpt: boolean;
}

export interface FormationRequest extends LienOrganisme {
  libelle: string;
  description?: string | null;
  typeFormation: TypeFormation;
  dateDebut: string;
  dateFin?: string | null;
  estStage: boolean;
}
