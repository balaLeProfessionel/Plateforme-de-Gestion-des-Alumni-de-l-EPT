import { Questionnaire, QuestionnaireRequest, TypeQuestion, aDesOptions } from '../../../../core/services/models/enquete.model';

/** Modèle du formulaire de l’éditeur : jamais de `null` dans les champs saisis (Signal Forms). */
export interface SaisieOption { id: string | null; libelle: string }

export interface SaisieQuestion {
  id: string | null;
  libelle: string;
  aide: string;
  type: TypeQuestion;
  obligatoire: boolean;
  options: SaisieOption[];
}

export interface SaisieSection { id: string | null; titre: string; description: string; questions: SaisieQuestion[] }

export interface SaisieQuestionnaire { titre: string; description: string; sections: SaisieSection[] }

export function nouvelleQuestion(): SaisieQuestion {
  return { id: null, libelle: '', aide: '', type: 'CHOIX_UNIQUE', obligatoire: false,
    options: [{ id: null, libelle: '' }, { id: null, libelle: '' }] };
}

export function nouvelleSection(numero: number): SaisieSection {
  return { id: null, titre: `Section ${numero}`, description: '', questions: [nouvelleQuestion()] };
}

export function questionnaireVierge(): SaisieQuestionnaire {
  return { titre: '', description: '', sections: [nouvelleSection(1)] };
}

export function saisieDepuis(questionnaire: Questionnaire): SaisieQuestionnaire {
  return {
    titre: questionnaire.titre,
    description: questionnaire.description ?? '',
    sections: questionnaire.sections.map((section) => ({
      id: section.id,
      titre: section.titre,
      description: section.description ?? '',
      questions: section.questions.map((question) => ({
        id: question.id,
        libelle: question.libelle,
        aide: question.aide ?? '',
        type: question.type,
        obligatoire: question.obligatoire,
        options: question.options.map((option) => ({ id: option.id, libelle: option.libelle })),
      })),
    })),
  };
}

/** Les options d’une question qui n’est pas à choix ne partent pas : le serveur les refuserait. */
export function requeteDepuis(saisie: SaisieQuestionnaire, version: number | null): QuestionnaireRequest {
  return {
    titre: saisie.titre.trim(),
    description: saisie.description.trim(),
    version,
    sections: saisie.sections.map((section) => ({
      id: section.id,
      titre: section.titre.trim(),
      description: section.description.trim(),
      questions: section.questions.map((question) => ({
        id: question.id,
        libelle: question.libelle.trim(),
        aide: question.aide.trim(),
        type: question.type,
        obligatoire: question.obligatoire,
        options: aDesOptions(question.type) ? question.options.map((o) => ({ id: o.id, libelle: o.libelle.trim() })) : [],
      })),
    })),
  };
}

/** Échange deux éléments voisins d’une liste, sans modifier l’original. */
export function deplacer<T>(liste: readonly T[], index: number, decalage: -1 | 1): T[] {
  const cible = index + decalage;
  if (cible < 0 || cible >= liste.length) return [...liste];
  const copie = [...liste];
  [copie[index], copie[cible]] = [copie[cible], copie[index]];
  return copie;
}
