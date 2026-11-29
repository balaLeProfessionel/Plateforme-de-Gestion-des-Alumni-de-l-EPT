/** Rôle d’un compte dans l’organisme qu’il représente (#215). */
export type RoleOrganisme = 'ADMINISTRATEUR' | 'RECRUTEUR';

export const LIBELLES_ROLE_ORGANISME: Record<RoleOrganisme, string> = {
  ADMINISTRATEUR: 'Administrateur',
  RECRUTEUR: 'Recruteur',
};

/** Où en est le compte organisme connecté : il représente l’organisme, sa demande attend, ou rien. */
export interface Rattachement {
  etat: 'RATTACHE' | 'DEMANDE_EN_ATTENTE' | 'AUCUN';
  organismeId: string | null;
  organismeNom: string | null;
  role: RoleOrganisme | null;
}

export interface MembreEquipe {
  id: string;
  prenom: string | null;
  nom: string;
  email: string;
  urlPhoto: string | null;
  role: RoleOrganisme | null;
  statut: 'ACTIF' | 'EN_ATTENTE' | 'SUSPENDU';
  moi: boolean;
}

export interface DemandeEquipe {
  id: string;
  prenom: string | null;
  nom: string;
  email: string;
  dateDemande: string | null;
}

export interface InvitationEquipe {
  id: string;
  email: string;
  role: RoleOrganisme;
  inviteePar: string;
  expireLe: string;
}

/** Équipe vue par l’un de ses comptes : demandes et invitations seulement pour un administrateur. */
export interface EquipeOrganisme {
  organismeId: string;
  organismeNom: string;
  monRole: RoleOrganisme;
  membres: MembreEquipe[];
  demandes: DemandeEquipe[];
  invitations: InvitationEquipe[];
}

export interface ApercuInvitation {
  organismeNom: string;
  email: string;
  role: RoleOrganisme;
}

/** Administration : un organisme dans une liste (recherche, doublons). */
export interface ResumeOrganismeAdmin {
  id: string;
  nom: string;
  statut: 'ACTIF' | 'EN_ATTENTE' | 'SUSPENDU';
  etablissementEpt: boolean;
  comptes: number;
}

export interface DoublonOrganismes {
  premier: ResumeOrganismeAdmin;
  second: ResumeOrganismeAdmin;
}

export interface CompteOrganismeAdmin {
  id: string;
  prenom: string | null;
  nom: string;
  email: string;
  role: RoleOrganisme | null;
  statut: 'ACTIF' | 'EN_ATTENTE' | 'SUSPENDU';
}

export interface OrganismeAdmin {
  id: string;
  nom: string;
  statut: 'ACTIF' | 'EN_ATTENTE' | 'SUSPENDU';
  etablissementEpt: boolean;
  comptes: CompteOrganismeAdmin[];
  demandes: CompteOrganismeAdmin[];
}

export interface ResultatFusion {
  gardeId: string;
  nom: string;
  rattaches: Record<string, number>;
}
