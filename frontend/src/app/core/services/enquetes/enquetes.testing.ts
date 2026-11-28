import { Campagne, Enquete, ResultatsCampagne, SectionQuestionnaire } from '../models/enquete.model';

/** Données d’essai partagées par les tests des enquêtes. */
export function campagneEssai(autres: Partial<Campagne> = {}): Campagne {
  return {
    id: 'c1', titre: 'Insertion 2026', description: 'Merci de répondre', questionnaire: { id: 'q1', titre: 'Insertion', nombreQuestions: 3 },
    dateOuverture: '2026-12-01T09:00:00Z', dateCloture: '2026-12-31T18:00:00Z', anonyme: false, statut: 'BROUILLON',
    ciblage: { roles: ['ALUMNI'], filieres: [], promotions: [2024], classes: [] },
    nombreInvites: 0, nombreSoumises: 0, nombreEnCours: 0, envois: [], version: 0,
    creeLe: '2026-11-20T10:00:00Z', modifieLe: '2026-11-20T10:00:00Z', ouverteLe: null, clotureeLe: null, archiveeLe: null,
    ...autres,
  };
}

export const SECTIONS_ESSAI: SectionQuestionnaire[] = [
  {
    id: 's1', titre: 'Situation', description: null, questions: [
      { id: 'situation', libelle: 'Situation actuelle', aide: null, type: 'CHOIX_UNIQUE', obligatoire: true,
        options: [{ id: 'emploi', libelle: 'En emploi' }, { id: 'recherche', libelle: 'En recherche' }] },
      { id: 'note', libelle: 'Satisfaction', aide: null, type: 'ECHELLE', obligatoire: false, options: [] },
    ],
  },
  {
    id: 's2', titre: 'Vos idées', description: null, questions: [
      { id: 'salaire', libelle: 'Salaire mensuel', aide: 'En FCFA', type: 'NOMBRE', obligatoire: false, options: [] },
      { id: 'idees', libelle: 'Suggestions', aide: null, type: 'TEXTE_LONG', obligatoire: true, options: [] },
    ],
  },
];

export function enqueteEssai(autres: Partial<Enquete> = {}): Enquete {
  return {
    campagneId: 'c1', titre: 'Insertion 2026', description: null, anonyme: true, dateCloture: '2026-12-31T18:00:00Z',
    statutCampagne: 'OUVERTE', statutReponse: null, soumiseLe: null, sections: SECTIONS_ESSAI, reponses: [], ...autres,
  };
}

export function resultatsEssai(): ResultatsCampagne {
  return {
    campagneId: 'c1', titre: 'Insertion 2026', statut: 'OUVERTE', anonyme: false, nombreInvites: 4, nombreSoumises: 2,
    sections: [{
      titre: 'Situation', questions: [
        { id: 'situation', libelle: 'Situation actuelle', type: 'CHOIX_UNIQUE', obligatoire: true, nombreReponses: 2,
          repartition: [{ libelle: 'En emploi', nombre: 1 }, { libelle: 'En recherche', nombre: 1 }],
          moyenne: null, minimum: null, maximum: null, datePlusAncienne: null, datePlusRecente: null, textes: [], textesTronques: false },
        { id: 'salaire', libelle: 'Salaire mensuel', type: 'NOMBRE', obligatoire: false, nombreReponses: 2, repartition: [],
          moyenne: 450000, minimum: 300000, maximum: 600000, datePlusAncienne: null, datePlusRecente: null, textes: [], textesTronques: false },
        { id: 'idees', libelle: 'Suggestions', type: 'TEXTE_LONG', obligatoire: false, nombreReponses: 1, repartition: [],
          moyenne: null, minimum: null, maximum: null, datePlusAncienne: null, datePlusRecente: null, textes: ['Plus de stages'], textesTronques: false },
      ],
    }],
  };
}
