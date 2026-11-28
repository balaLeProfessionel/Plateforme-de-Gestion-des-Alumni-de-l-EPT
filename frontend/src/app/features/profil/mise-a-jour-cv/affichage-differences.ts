import { libelleNiveau, nomLangue } from '../../../core/data/langues';
import { nomPays } from '../../../core/data/pays';
import { TYPES_CONTRAT } from '../../../core/data/types-contrat';
import { TYPES_FORMATION } from '../../../core/data/types-formation';
import { ChampIdentiteCv, ChampParcoursCv, LangueProposee } from '../../../core/services/models/import-cv.model';

// Mise en forme lisible des propositions d'un CV : libellés des champs, dates et valeurs codées.

const MOIS = ['janv.', 'févr.', 'mars', 'avr.', 'mai', 'juin', 'juil.', 'août', 'sept.', 'oct.', 'nov.', 'déc.'];

const LIBELLES_IDENTITE: Record<ChampIdentiteCv, string> = {
  bio: 'Présentation',
  posteActuel: 'Poste actuel',
  villeResidence: 'Ville',
  paysResidence: 'Pays',
  telephone: 'Téléphone',
  lienLinkedin: 'LinkedIn',
  lienPortfolio: 'Portfolio'
};

const LIBELLES_PARCOURS: Record<ChampParcoursCv, string> = {
  libelle: 'Intitulé',
  poste: 'Poste',
  typeFormation: 'Type',
  typeContrat: 'Contrat',
  dateDebut: 'Début',
  dateFin: 'Fin',
  description: 'Description'
};

export function libelleChampIdentite(champ: ChampIdentiteCv): string {
  return LIBELLES_IDENTITE[champ];
}

export function libelleChampParcours(champ: ChampParcoursCv): string {
  return LIBELLES_PARCOURS[champ];
}

/** « 2017-09 » → « sept. 2017 », « 2017 » → « 2017 ». */
export function dateLisible(date: string | null): string | null {
  if (!date) return null;
  const [annee, mois] = date.split('-');
  return mois ? `${MOIS[Number(mois) - 1] ?? ''} ${annee}`.trim() : annee;
}

export function periodeLisible(debut: string | null, fin: string | null, enCours: boolean | null): string {
  const depart = dateLisible(debut ?? fin);
  const arrivee = enCours ? 'aujourd’hui' : dateLisible(fin);
  if (!depart) return '';
  return arrivee && arrivee !== depart ? `${depart} – ${arrivee}` : depart;
}

export function valeurIdentite(champ: ChampIdentiteCv, valeur: string | null): string {
  if (!valeur) return 'Non renseigné';
  return champ === 'paysResidence' ? (nomPays(valeur) ?? valeur) : valeur;
}

export function valeurParcours(champ: ChampParcoursCv, valeur: string | null): string {
  switch (champ) {
    case 'dateFin':
      return dateLisible(valeur) ?? 'En cours';
    case 'dateDebut':
      return dateLisible(valeur) ?? 'Non renseigné';
    case 'typeFormation':
      return TYPES_FORMATION.find((t) => t.value === valeur)?.label ?? valeur ?? 'Non renseigné';
    case 'typeContrat':
      return TYPES_CONTRAT.find((t) => t.value === valeur)?.label ?? valeur ?? 'Non renseigné';
    default:
      return valeur || 'Non renseigné';
  }
}

export function libelleLangue(langue: LangueProposee): string {
  const nom = nomLangue(langue.code);
  return langue.nature === 'NOUVEAU'
    ? `${nom} · ${libelleNiveau(langue.niveauPropose)}`
    : `${nom} : ${libelleNiveau(langue.niveauActuel ?? '')} → ${libelleNiveau(langue.niveauPropose)}`;
}
