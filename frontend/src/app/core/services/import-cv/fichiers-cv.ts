import { DisponibiliteImportCv } from '../models/import-cv.model';

// Règles du serveur sur les fichiers d'un CV, vérifiées avant l'envoi pour prévenir tout de suite.

const TYPES_DOCUMENT = ['application/pdf', 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'];
const EXTENSIONS_DOCUMENT = /\.(pdf|docx)$/i;
const EXTENSIONS_IMAGE = /\.(jpe?g|png|webp)$/i;

/** Intervalle de suivi de l'analyse, et délai au-delà duquel on cesse d'attendre à l'écran. */
export const INTERVALLE_SUIVI_CV_MS = 2000;
export const ATTENTE_MAX_CV_MS = 3 * 60 * 1000;

function estDocument(fichier: File): boolean {
  return TYPES_DOCUMENT.includes(fichier.type) || EXTENSIONS_DOCUMENT.test(fichier.name);
}

function estImage(fichier: File): boolean {
  return fichier.type.startsWith('image/') || EXTENSIONS_IMAGE.test(fichier.name);
}

export function tailleLisible(octets: number): string {
  return octets >= 1024 * 1024 ? `${(octets / (1024 * 1024)).toFixed(1)} Mo` : `${Math.ceil(octets / 1024)} Ko`;
}

export function formatsCvAcceptes(disponibilite: DisponibiliteImportCv | null): string {
  return disponibilite?.imagesAcceptees
    ? '.pdf,.docx,.jpg,.jpeg,.png,.webp,application/pdf,image/jpeg,image/png,image/webp'
    : '.pdf,.docx,application/pdf';
}

/** Message prêt à afficher, ou null si les fichiers peuvent partir. */
export function verifierFichiersCv(fichiers: readonly File[], disponibilite: DisponibiliteImportCv | null): string | null {
  if (!disponibilite || fichiers.length === 0) return null;
  const max = disponibilite.fichiersMax;
  if (fichiers.some((f) => !estDocument(f) && !estImage(f))) {
    return 'Format non accepté : déposez un PDF, un fichier Word (.docx) ou des images JPG, PNG ou WebP.';
  }
  if (fichiers.some((f) => estImage(f) && !estDocument(f)) && !disponibilite.imagesAcceptees) {
    return 'Les images ne sont pas acceptées pour le moment : déposez un PDF ou un fichier Word.';
  }
  if (fichiers.some(estDocument) && fichiers.length > 1) {
    return `Déposez un seul PDF ou fichier Word, ou jusqu’à ${max} images.`;
  }
  if (fichiers.length > max) {
    return `${max} fichiers au plus.`;
  }
  if (fichiers.some((f) => f.size > disponibilite.tailleMaxOctets)) {
    return `Chaque fichier doit faire ${tailleLisible(disponibilite.tailleMaxOctets)} au plus.`;
  }
  return null;
}

/** Erreur d'envoi : le serveur refuse les fichiers trop lourds avant même de lire la requête (413). */
export function messageEnvoiCv(erreur: { status?: number; error?: { message?: string } }): string {
  return erreur?.status === 413
    ? 'Les fichiers sont trop lourds : 10 Mo par fichier et 30 Mo en tout.'
    : (erreur?.error?.message ?? 'L’envoi a échoué. Vérifiez votre connexion et réessayez.');
}
