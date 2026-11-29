/** Formats partagés par les graphiques et les tableaux ; une valeur absente s’écrit « — ». */
const POURCENT = new Intl.NumberFormat('fr-FR', { style: 'percent', maximumFractionDigits: 0 });
const NOMBRE = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 1 });
const NOMS_PAYS = new Intl.DisplayNames(['fr'], { type: 'region' });

export function effectif(nombre: number | null): string {
  return nombre === null ? '—' : NOMBRE.format(nombre);
}

export function pourcentage(taux: number | null): string {
  return taux === null ? '—' : POURCENT.format(taux);
}

export function mois(valeur: number | null): string {
  return valeur === null ? '—' : `${NOMBRE.format(valeur)} mois`;
}

export function nomPays(code: string): string {
  try {
    return NOMS_PAYS.of(code) ?? code;
  } catch {
    return code;
  }
}
