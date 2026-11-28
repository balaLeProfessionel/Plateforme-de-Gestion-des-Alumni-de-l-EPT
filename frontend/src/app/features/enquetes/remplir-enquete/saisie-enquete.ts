import { QuestionEnquete, SectionQuestionnaire, ValeurReponse } from '../../../core/services/models/enquete.model';

/** Réponse en cours de saisie : texte, nombre (en texte pour accepter la virgule), date, choix cochés. */
export interface SaisieReponse {
  questionId: string;
  texte: string;
  nombre: string;
  date: string;
  optionIds: string[];
}

export const LONGUEURS = { TEXTE_COURT: 300, TEXTE_LONG: 4000 } as const;

export function questionsDe(sections: readonly SectionQuestionnaire[]): QuestionEnquete[] {
  return sections.flatMap((section) => section.questions);
}

export function saisiesDepuis(questions: readonly QuestionEnquete[], valeurs: readonly ValeurReponse[]): SaisieReponse[] {
  const parQuestion = new Map(valeurs.map((v) => [v.questionId, v]));
  return questions.map((question) => {
    const valeur = parQuestion.get(question.id);
    return {
      questionId: question.id,
      texte: valeur?.texte ?? '',
      nombre: valeur?.nombre === null || valeur?.nombre === undefined ? '' : String(valeur.nombre),
      date: valeur?.date ?? '',
      optionIds: valeur?.optionIds ?? [],
    };
  });
}

/** « 12,5 » → 12.5 ; null si vide ou illisible. */
export function lireNombre(texte: string): number | null {
  const normalise = texte.trim().replace(/\s/g, '').replace(',', '.');
  return normalise && /^-?\d+(\.\d{1,2})?$/.test(normalise) ? Number(normalise) : null;
}

export function estVide(saisie: SaisieReponse, question: QuestionEnquete): boolean {
  switch (question.type) {
    case 'TEXTE_COURT': case 'TEXTE_LONG': return !saisie.texte.trim();
    case 'NOMBRE': case 'ECHELLE': return !saisie.nombre.trim();
    case 'DATE': return !saisie.date;
    default: return saisie.optionIds.length === 0;
  }
}

/** Message d’erreur d’une réponse, ou null. Les règles reprennent celles du serveur. */
export function erreurDe(saisie: SaisieReponse, question: QuestionEnquete): string | null {
  if (estVide(saisie, question)) return question.obligatoire ? 'Cette question attend une réponse.' : null;
  if (question.type === 'TEXTE_COURT' || question.type === 'TEXTE_LONG') {
    const max = LONGUEURS[question.type];
    return saisie.texte.trim().length > max ? `${max.toLocaleString('fr-FR')} caractères au maximum.` : null;
  }
  if (question.type === 'NOMBRE') {
    const nombre = lireNombre(saisie.nombre);
    return nombre === null || Math.abs(nombre) >= 1e12 ? 'Écrivez un nombre, avec au plus deux décimales.' : null;
  }
  return null;
}

/** Valeurs envoyées au serveur : une réponse vide n’est pas envoyée. */
export function valeursDepuis(saisies: readonly SaisieReponse[], questions: readonly QuestionEnquete[]): ValeurReponse[] {
  return saisies.flatMap((saisie, index) => {
    const question = questions[index];
    if (!question || estVide(saisie, question)) return [];
    const nombre = question.type === 'NOMBRE' || question.type === 'ECHELLE' ? lireNombre(saisie.nombre) : null;
    if ((question.type === 'NOMBRE' || question.type === 'ECHELLE') && nombre === null) return [];
    return [{
      questionId: saisie.questionId,
      texte: question.type === 'TEXTE_COURT' || question.type === 'TEXTE_LONG' ? saisie.texte.trim() : null,
      nombre,
      date: question.type === 'DATE' ? saisie.date : null,
      optionIds: question.type === 'CHOIX_UNIQUE' || question.type === 'CHOIX_MULTIPLE' ? saisie.optionIds : [],
    }];
  });
}
