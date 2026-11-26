// Contenu statique des pages publiques, en attendant une route publique de l'API.

export interface ChiffreCle {
  /** Classe PrimeIcons. */
  icone: string;
  /** `null` : module pas encore livré, affiché « À venir ». */
  valeur: number | null;
  libelle: string;
}

export interface LienEcole {
  nom: string;
  /** Classe PrimeIcons. */
  icone: string;
  url: string;
}

/** Une photo de la page d'accueil, affichée en mode `fill` et recadrée par `cadrage` (`object-position`). */
export interface PhotoVitrine {
  src: string;
  /** Vide pour une photo décorative. */
  alt: string;
  cadrage?: string;
}

export interface LienVitrine {
  libelle: string;
  lien: string;
  fragment?: string;
  /** Précision lue par les lecteurs d'écran ou affichée, pour ne pas présenter comme disponible ce qui ne l'est pas. */
  precision?: 'À venir' | 'Après connexion';
}

// Relevés dans le pied de page de ept.edu.sn le 29/10/2026.
export const LIENS_ECOLE: readonly LienEcole[] = [
  {
    nom: 'LinkedIn',
    icone: 'pi pi-linkedin',
    url: 'https://www.linkedin.com/in/ecole-polytechnique-thi%C3%A8s-l%E2%80%99officiel-b32426147/'
  },
  { nom: 'Facebook', icone: 'pi pi-facebook', url: 'https://www.facebook.com/eptthies' },
  { nom: 'YouTube', icone: 'pi pi-youtube', url: 'https://www.youtube.com/@eptchaineofficielle7189' },
  { nom: 'E-mail', icone: 'pi pi-envelope', url: 'mailto:contact@ept.sn' }
];

export const SITE_ECOLE = 'https://ept.edu.sn';

// Lu par la page de connexion. Valeurs provisoires : à confirmer par l'école
// ou à brancher sur le backend avant la mise en ligne.
export const CHIFFRES_CLES: readonly ChiffreCle[] = [
  { icone: 'pi pi-flag', valeur: 43, libelle: 'Nationalités' },
  { icone: 'pi pi-graduation-cap', valeur: 3727, libelle: 'Alumni' },
  { icone: 'pi pi-users', valeur: null, libelle: 'Offres d’emploi' },
  { icone: 'pi pi-thumbs-up', valeur: 200, libelle: 'Fans' }
];

const DIPLOMES = CHIFFRES_CLES.find((chiffre) => chiffre.libelle === 'Alumni')?.valeur ?? null;
const NATIONALITES = CHIFFRES_CLES.find((chiffre) => chiffre.libelle === 'Nationalités')?.valeur ?? null;

export const ANNEE_CREATION = 1973;

export interface ChiffreAccueil {
  valeur: number;
  libelle: string;
  /** Tant que l'école ne l'a pas confirmé. */
  provisoire: boolean;
  /** Une année s'écrit sans séparateur de milliers. */
  annee?: boolean;
}

export const CHIFFRES_ACCUEIL: readonly ChiffreAccueil[] = [
  ...(DIPLOMES === null ? [] : [{ valeur: DIPLOMES, libelle: 'diplômés', provisoire: true }]),
  ...(NATIONALITES === null ? [] : [{ valeur: NATIONALITES, libelle: 'nationalités', provisoire: true }]),
  { valeur: ANNEE_CREATION, libelle: 'année de création de l’école', provisoire: false, annee: true }
];

/** Rubriques de la barre de navigation publique, chacune avec sa liste déroulante. */
export interface LienRubrique {
  libelle: string;
  lien: string;
  fragment?: string;
  /** Précision affichée sous le libellé, pour ne pas présenter comme disponible ce qui ne l'est pas. */
  precision?: 'À venir' | 'Après connexion';
}

export interface MenuRubrique {
  id: string;
  libelle: string;
  liens: readonly LienRubrique[];
}

export const MENUS_ENTETE: readonly MenuRubrique[] = [
  {
    id: 'communaute',
    libelle: 'Communauté',
    liens: [
      { libelle: 'Annuaire des diplômés', lien: '/annuaire-diplomes' },
      { libelle: 'Mentorat', lien: '/mentorat', precision: 'Après connexion' },
      { libelle: 'Messagerie et espace communautaire', lien: '/messagerie', precision: 'À venir' }
    ]
  },
  {
    id: 'actualite',
    libelle: 'Actualité',
    liens: [
      { libelle: 'Prochains événements', lien: '/', fragment: 'actualites' },
      { libelle: 'Tous les événements', lien: '/evenements', precision: 'Après connexion' }
    ]
  },
  {
    id: 'carriere',
    libelle: 'Carrière',
    liens: [
      { libelle: 'Stages', lien: '/stages', precision: 'Après connexion' },
      { libelle: 'Mobilités', lien: '/mobilites', precision: 'Après connexion' },
      { libelle: 'Insertion professionnelle', lien: '/insertion', precision: 'À venir' }
    ]
  },
  {
    id: 'offres',
    libelle: 'Offres d’emploi',
    liens: [
      { libelle: 'Consulter les offres', lien: '/offres-emploi', precision: 'À venir' },
      { libelle: 'Publier une offre', lien: '/publier-offre', precision: 'À venir' }
    ]
  },
  {
    id: 'partenariats',
    libelle: 'Partenariats',
    liens: [
      { libelle: 'Partenariats de l’école', lien: '/partenariats', precision: 'À venir' },
      { libelle: 'Conventions', lien: '/conventions', precision: 'À venir' },
      { libelle: 'Créer un compte organisme', lien: '/inscription' }
    ]
  }
];

// Photos provisoires (dossier `public/images/vitrine/`) : un fichier par emplacement, à remplacer
// par les photos définitives de l'école sans toucher au code.
const photo = (nom: string, alt: string, cadrage?: string): PhotoVitrine => ({ src: `images/vitrine/${nom}.jpg`, alt, cadrage });

export const PHOTOS_BANNIERE: readonly PhotoVitrine[] = [
  photo('banniere-1', 'Une étudiante de l’EPT en uniforme feuillette le livret de l’école.', '62% 40%'),
  photo('banniere-2', 'Une étudiante souriante devant l’auditorium de l’EPT.', '63% 50%'),
  photo('banniere-3', 'Un étudiant en polo de l’EPT sur le campus.', '68% 50%')
];

export const TETES_BANNIERE: readonly PhotoVitrine[] = [
  photo('tete-1', '', '25% 30%'),
  photo('tete-2', '', '50% 30%'),
  photo('tete-3', '', '35% 25%')
];

export const PHOTOS_CAMPUS = {
  grande: photo('campus-grande', 'Vue aérienne du campus de l’EPT, entre palmiers et bâtiments.'),
  ronde: photo('campus-ronde', 'Trois étudiants en uniforme devant l’auditorium.', '50% 30%')
};

export const REPERES_CAMPUS: readonly { titre: string; texte: string }[] = [
  { titre: 'Par promotion', texte: 'Retrouvez ceux qui sont sortis la même année que vous.' },
  { titre: 'Par filière', texte: 'Voyez où travaillent les diplômés de votre spécialité.' },
  { titre: 'Comptes vérifiés', texte: 'L’école confirme qui est diplômé : vous savez à qui vous parlez.' }
];

export interface VoletPlateforme extends LienVitrine {
  titre: string;
  description: string;
  photo: PhotoVitrine;
}

export const VOLETS_PLATEFORME: readonly VoletPlateforme[] = [
  {
    titre: 'Annuaire',
    description: 'Recherchez un diplômé par nom, filière ou promotion. Chaque profil indique son rôle et le statut de son compte.',
    libelle: 'Rechercher un diplômé',
    lien: '/annuaire-diplomes',
    photo: photo('volet-annuaire', '', '50% 55%')
  },
  {
    titre: 'Mentorat',
    description: 'Les diplômés proposent leur accompagnement, les étudiants envoient leur demande.',
    libelle: 'Accéder au mentorat',
    lien: '/mentorat',
    precision: 'Après connexion',
    photo: photo('volet-mentorat', '', '40% 35%')
  },
  {
    titre: 'Événements',
    description: 'Les rendez-vous officiels de l’école, avec la date, le lieu et l’inscription.',
    libelle: 'Voir les prochains événements',
    lien: '/',
    fragment: 'actualites',
    photo: photo('volet-evenements', '', '50% 40%')
  },
  {
    titre: 'Stages et mobilités',
    description: 'Demandes de stage, conventions et mobilités suivies au même endroit.',
    libelle: 'En savoir plus',
    lien: '/stages',
    precision: 'À venir',
    photo: photo('volet-stages', '', '30% 40%')
  }
];

export interface ProfilVitrine {
  titre: string;
  description: string;
  action: string;
  lien: string;
  photo: PhotoVitrine;
}

export const PROFILS_VITRINE: readonly ProfilVitrine[] = [
  {
    titre: 'Vous êtes diplômé',
    description: 'Tenez votre parcours à jour, retrouvez votre promotion et proposez du mentorat.',
    action: 'Créer mon compte',
    lien: '/inscription',
    photo: photo('profil-diplome', '', '70% 30%')
  },
  {
    titre: 'Vous êtes étudiant',
    description: 'Votre compte est créé par l’école. Connectez-vous pour trouver un mentor et préparer vos stages.',
    action: 'Se connecter',
    lien: '/connexion',
    photo: photo('profil-etudiant', '', '70% 30%')
  },
  {
    titre: 'Vous représentez un organisme',
    description: 'Complétez la fiche de votre organisme partenaire et publiez sous son nom.',
    action: 'Présenter mon organisme',
    lien: '/inscription',
    photo: photo('profil-organisme', '', '50% 30%')
  }
];

export interface PhotoPromotion extends PhotoVitrine {
  forme: 'arche' | 'carre' | 'paysage';
  /** Par exemple « Promotion 1998, génie civil » ; `null` tant que l'école ne l'a pas confirmée. */
  legende: string | null;
}

/** En dessous de ce nombre de photos, la pellicule des promotions ne s'affiche pas. */
export const PHOTOS_PROMOTIONS_MIN = 4;

export const PHOTOS_PROMOTIONS: readonly PhotoPromotion[] = [
  { ...photo('promotion-1', 'Deux étudiants en uniforme, pouce levé, avec le livret de l’école.'), forme: 'arche', legende: null },
  { ...photo('promotion-2', 'Des enseignants et des étudiants lors d’une cérémonie officielle à l’EPT.', '50% 40%'), forme: 'carre', legende: null },
  { ...photo('promotion-3', 'Une étudiante lit le livret de l’école.', '60% 50%'), forme: 'arche', legende: null },
  { ...photo('promotion-4', 'Les élèves ingénieurs en uniforme, alignés sur la place du campus.'), forme: 'paysage', legende: null },
  { ...photo('promotion-5', 'Trois étudiants consultent un document.'), forme: 'arche', legende: null },
  { ...photo('promotion-6', 'Trois personnes échangent devant le logo de l’école.'), forme: 'carre', legende: null },
  { ...photo('promotion-7', 'Un étudiant en polo de l’EPT sur le campus.', '68% 50%'), forme: 'arche', legende: null }
];

export const PHOTO_APPEL_FINAL = photo('appel-final', '', '50% 22%');

export interface RubriqueAVenir {
  titre: string;
  description: string;
  enAttendant: string;
}

// Modules du sujet et du backlog sans écran à ce jour : aucune date n'est annoncée. La clé est le chemin de la route.
export const RUBRIQUES_A_VENIR = {
  messagerie: {
    titre: 'Messagerie et espace communautaire',
    description: 'Elle permettra aux membres d’échanger entre eux et avec l’école.',
    enAttendant: 'En attendant, vous pouvez retrouver un diplômé dans l’annuaire.'
  },
  partenariats: {
    titre: 'Partenariats de l’école',
    description: 'Elle présentera les partenariats de l’école et les organismes avec lesquels elle collabore.',
    enAttendant: 'En attendant, un organisme partenaire peut déjà créer son compte.'
  },
  conventions: {
    titre: 'Conventions',
    description: 'Elle permettra de suivre les conventions cadre, de stage et de mobilité.',
    enAttendant: 'En attendant, un organisme partenaire peut déjà créer son compte.'
  },
  stages: {
    titre: 'Stages',
    description: 'Elle permettra de suivre les stages : demandes, conventions et encadrement.',
    enAttendant: 'En attendant, vous pouvez proposer ou demander un mentorat après connexion.'
  },
  insertion: {
    titre: 'Insertion professionnelle',
    description: 'Elle présentera les statistiques d’insertion professionnelle des diplômés de l’école.',
    enAttendant: 'En attendant, vous pouvez retrouver un diplômé dans l’annuaire.'
  },
  mobilites: {
    titre: 'Mobilités',
    description: 'Les échanges, doubles diplômes et séjours d’enseignement proposés par les établissements partenaires de l’EPT, avec le dépôt des candidatures en ligne.',
    enAttendant: 'Connectez-vous pour consulter les offres et candidater.'
  },
  'offres-emploi': {
    titre: 'Offres d’emploi',
    description: 'Elle présentera les offres d’emploi proposées aux diplômés.',
    enAttendant: 'En attendant, vous pouvez proposer ou demander un mentorat après connexion.'
  },
  'publier-offre': {
    titre: 'Publier une offre',
    description: 'Elle permettra aux organismes partenaires de publier leurs offres d’emploi.',
    enAttendant: 'En attendant, un organisme partenaire peut déjà créer son compte.'
  }
} satisfies Record<string, RubriqueAVenir>;

/** Colonnes du pied de page public. */
export const COLONNES_PIED: readonly { titre: string; liens: readonly LienVitrine[] }[] = [
  {
    titre: 'Plateforme',
    liens: [
      { libelle: 'Annuaire des diplômés', lien: '/annuaire-diplomes' },
      { libelle: 'Mentorat', lien: '/mentorat', precision: 'Après connexion' },
      { libelle: 'Prochains événements', lien: '/', fragment: 'actualites' },
      { libelle: 'Rechercher sur le site', lien: '/recherche' }
    ]
  },
  {
    titre: 'Bientôt',
    liens: (['stages', 'mobilites', 'conventions', 'partenariats', 'offres-emploi'] as const).map((chemin) => ({
      libelle: RUBRIQUES_A_VENIR[chemin].titre,
      lien: `/${chemin}`,
      precision: 'À venir' as const
    }))
  },
  {
    titre: 'Compte',
    liens: [
      { libelle: 'Se connecter', lien: '/connexion' },
      { libelle: 'Créer un compte', lien: '/inscription' },
      { libelle: 'Créer un compte organisme', lien: '/inscription' }
    ]
  }
];
