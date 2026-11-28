import { Classe } from './classe.model';

/** Miroir des records du paquet enquete (backend). */
export type TypeQuestion = 'CHOIX_UNIQUE' | 'CHOIX_MULTIPLE' | 'TEXTE_COURT' | 'TEXTE_LONG' | 'NOMBRE' | 'ECHELLE' | 'DATE';

export const TYPES_QUESTION: readonly TypeQuestion[] = [
  'CHOIX_UNIQUE', 'CHOIX_MULTIPLE', 'TEXTE_COURT', 'TEXTE_LONG', 'NOMBRE', 'ECHELLE', 'DATE',
];

export const LIBELLES_TYPE_QUESTION: Record<TypeQuestion, string> = {
  CHOIX_UNIQUE: 'Choix unique',
  CHOIX_MULTIPLE: 'Choix multiple',
  TEXTE_COURT: 'Texte court',
  TEXTE_LONG: 'Texte long',
  NOMBRE: 'Nombre',
  ECHELLE: 'Échelle de 1 à 5',
  DATE: 'Date',
};

export function aDesOptions(type: TypeQuestion): boolean {
  return type === 'CHOIX_UNIQUE' || type === 'CHOIX_MULTIPLE';
}

export interface OptionQuestion { id: string; libelle: string }

export interface QuestionEnquete {
  id: string;
  libelle: string;
  aide: string | null;
  type: TypeQuestion;
  obligatoire: boolean;
  options: OptionQuestion[];
}

export interface SectionQuestionnaire {
  id: string;
  titre: string;
  description: string | null;
  questions: QuestionEnquete[];
}

export interface Questionnaire {
  id: string;
  titre: string;
  description: string | null;
  modele: boolean;
  verrouille: boolean;
  version: number;
  creeLe: string;
  modifieLe: string;
  sections: SectionQuestionnaire[];
}

export interface ResumeQuestionnaire {
  id: string;
  titre: string;
  description: string | null;
  modele: boolean;
  verrouille: boolean;
  nombreSections: number;
  nombreQuestions: number;
  modifieLe: string;
}

/** Corps de POST et PUT : toute la structure, dans l'ordre d'affichage. `id` sert à un questionnaire verrouillé. */
export interface QuestionnaireRequest {
  titre: string;
  description: string;
  version: number | null;
  sections: {
    id: string | null;
    titre: string;
    description: string;
    questions: {
      id: string | null;
      libelle: string;
      aide: string;
      type: TypeQuestion;
      obligatoire: boolean;
      options: { id: string | null; libelle: string }[];
    }[];
  }[];
}

/** Limites identiques au serveur (QuestionnaireRequest, QuestionnaireService). */
export const LIMITES_QUESTIONNAIRE = { sections: 20, questionsParSection: 50, questions: 200, options: 20 } as const;

// ── Campagnes (#51, #54, #55) ─────────────────────────────────────────────────────────────────────────────────

export type StatutCampagne = 'BROUILLON' | 'PROGRAMMEE' | 'OUVERTE' | 'CLOTUREE' | 'ARCHIVEE';
export type TypeRelance = 'OUVERTURE' | 'J_MOINS_7' | 'J_MOINS_2' | 'MANUELLE';
export type RoleCiblable = 'ALUMNI' | 'ETUDIANT' | 'PERSONNEL';

export const LIBELLES_STATUT_CAMPAGNE: Record<StatutCampagne, string> = {
  BROUILLON: 'Brouillon',
  PROGRAMMEE: 'Programmée',
  OUVERTE: 'Ouverte',
  CLOTUREE: 'Clôturée',
  ARCHIVEE: 'Archivée',
};

export const LIBELLES_TYPE_RELANCE: Record<TypeRelance, string> = {
  OUVERTURE: 'Annonce d’ouverture',
  J_MOINS_7: 'Rappel à 7 jours de la clôture',
  J_MOINS_2: 'Rappel à 2 jours de la clôture',
  MANUELLE: 'Relance manuelle',
};

export const ROLES_CIBLABLES: readonly { role: RoleCiblable; libelle: string }[] = [
  { role: 'ALUMNI', libelle: 'Alumni' },
  { role: 'ETUDIANT', libelle: 'Étudiants' },
  { role: 'PERSONNEL', libelle: 'Personnel' },
];

export interface CiblageRequest {
  roles: RoleCiblable[];
  filiereIds: string[];
  promotions: number[];
  classes: Classe[];
}

export interface CampagneRequest {
  titre: string;
  description: string;
  questionnaireId: string;
  dateOuverture: string;
  dateCloture: string;
  anonyme: boolean;
  ciblage: CiblageRequest;
  version: number | null;
}

export interface Campagne {
  id: string;
  titre: string;
  description: string | null;
  questionnaire: { id: string; titre: string; nombreQuestions: number };
  dateOuverture: string;
  dateCloture: string;
  anonyme: boolean;
  statut: StatutCampagne;
  ciblage: { roles: RoleCiblable[]; filieres: { id: string; nom: string }[]; promotions: number[]; classes: Classe[] };
  nombreInvites: number;
  nombreSoumises: number;
  nombreEnCours: number;
  envois: { type: TypeRelance; nombreDestinataires: number; envoyeeLe: string }[];
  version: number;
  creeLe: string;
  modifieLe: string;
  ouverteLe: string | null;
  clotureeLe: string | null;
  archiveeLe: string | null;
}

export interface ResumeCampagne {
  id: string;
  titre: string;
  questionnaire: string;
  statut: StatutCampagne;
  dateOuverture: string;
  dateCloture: string;
  anonyme: boolean;
  nombreInvites: number;
  nombreSoumises: number;
}

export interface Repartition { libelle: string; nombre: number }

export interface ResultatQuestion {
  id: string;
  libelle: string;
  type: TypeQuestion;
  obligatoire: boolean;
  nombreReponses: number;
  repartition: Repartition[];
  moyenne: number | null;
  minimum: number | null;
  maximum: number | null;
  datePlusAncienne: string | null;
  datePlusRecente: string | null;
  textes: string[];
  textesTronques: boolean;
}

export interface ResultatsCampagne {
  campagneId: string;
  titre: string;
  statut: StatutCampagne;
  anonyme: boolean;
  nombreInvites: number;
  nombreSoumises: number;
  sections: { titre: string; questions: ResultatQuestion[] }[];
}

/** Taux de réponse en pourcentage entier (0 sans invité). */
export function tauxReponse(soumises: number, invites: number): number {
  return invites === 0 ? 0 : Math.round((soumises * 100) / invites);
}

// ── Réponse d’un membre (#53) ─────────────────────────────────────────────────────────────────────────────────

export type StatutReponse = 'EN_COURS' | 'SOUMISE';

export interface ValeurReponse {
  questionId: string;
  texte: string | null;
  nombre: number | null;
  date: string | null;
  optionIds: string[];
}

export interface Enquete {
  campagneId: string;
  titre: string;
  description: string | null;
  anonyme: boolean;
  dateCloture: string;
  statutCampagne: StatutCampagne;
  statutReponse: StatutReponse | null;
  soumiseLe: string | null;
  sections: SectionQuestionnaire[];
  reponses: ValeurReponse[];
}

export interface EnqueteARemplir {
  campagneId: string;
  titre: string;
  dateCloture: string;
  commencee: boolean;
}
