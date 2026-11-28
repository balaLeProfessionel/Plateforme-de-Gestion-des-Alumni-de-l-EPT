import { Classe } from '../../../../core/services/models/classe.model';
import { Campagne, CampagneRequest, CiblageRequest, RoleCiblable } from '../../../../core/services/models/enquete.model';

/** Modèle du formulaire de campagne : dates en heure locale (« datetime-local »), promotions en texte libre. */
export interface SaisieCampagne {
  titre: string;
  description: string;
  questionnaireId: string;
  ouverture: string;
  cloture: string;
  anonyme: boolean;
  roles: RoleCiblable[];
  filiereIds: string[];
  promotions: string;
  classes: Classe[];
}

export function campagneVierge(): SaisieCampagne {
  return {
    titre: '', description: '', questionnaireId: '', ouverture: '', cloture: '', anonyme: false,
    roles: ['ALUMNI'], filiereIds: [], promotions: '', classes: [],
  };
}

export function saisieDepuis(campagne: Campagne): SaisieCampagne {
  return {
    titre: campagne.titre,
    description: campagne.description ?? '',
    questionnaireId: campagne.questionnaire.id,
    ouverture: versLocal(campagne.dateOuverture),
    cloture: versLocal(campagne.dateCloture),
    anonyme: campagne.anonyme,
    roles: [...campagne.ciblage.roles],
    filiereIds: campagne.ciblage.filieres.map((f) => f.id),
    promotions: campagne.ciblage.promotions.join(', '),
    classes: [...campagne.ciblage.classes],
  };
}

/** « 2019, 2020 2021 » → [2019, 2020, 2021] ; null si un élément n’est pas une année. */
export function lirePromotions(texte: string): number[] | null {
  const morceaux = texte.split(/[\s,;]+/).filter(Boolean);
  if (morceaux.some((m) => !/^\d{4}$/.test(m) || Number(m) < 1950 || Number(m) > 2100)) return null;
  return [...new Set(morceaux.map(Number))].sort((a, b) => a - b);
}

export function ciblageDepuis(saisie: SaisieCampagne): CiblageRequest {
  return {
    roles: saisie.roles,
    filiereIds: saisie.filiereIds,
    promotions: saisie.roles.includes('ALUMNI') ? lirePromotions(saisie.promotions) ?? [] : [],
    classes: saisie.roles.includes('ETUDIANT') ? saisie.classes : [],
  };
}

export function requeteDepuis(saisie: SaisieCampagne, version: number | null): CampagneRequest {
  return {
    titre: saisie.titre.trim(),
    description: saisie.description.trim(),
    questionnaireId: saisie.questionnaireId,
    dateOuverture: versIso(saisie.ouverture),
    dateCloture: versIso(saisie.cloture),
    anonyme: saisie.anonyme,
    ciblage: ciblageDepuis(saisie),
    version,
  };
}

/** Bascule une valeur dans une liste (cases à cocher). */
export function basculer<T>(liste: readonly T[], valeur: T): T[] {
  return liste.includes(valeur) ? liste.filter((v) => v !== valeur) : [...liste, valeur];
}

const deux = (n: number) => String(n).padStart(2, '0');

export function versLocal(iso: string): string {
  const d = new Date(iso);
  return `${d.getFullYear()}-${deux(d.getMonth() + 1)}-${deux(d.getDate())}T${deux(d.getHours())}:${deux(d.getMinutes())}`;
}

export function versIso(local: string): string {
  return new Date(local).toISOString();
}
