import {
  CATEGORIES_SITUATION, CategorieSituation, CompteStatistique, ContratsDuSecteur, LIBELLES_CATEGORIE,
  PariteInsertion,
  RepartitionInsertion,
} from '../../core/services/models/statistiques.model';
import { effectif, nomPays, pourcentage } from './format';
import { themeActif } from '../../core/theme/theme';
import { CARTE_MONDE, OptionsGraphique } from './graphique/echarts';

/**
 * Options ECharts des statistiques. Couleurs validées (contrôle de lisibilité et de daltonisme, mode clair) :
 * situations bleu / or / ciel puis deux gris ; génies dans un ordre fixe, une couleur par génie quel que soit le
 * filtre. Le ciel reste sous 3:1 sur blanc : chaque graphique a une légende, des étiquettes et un tableau.
 */
export const COULEURS_SITUATION: Record<CategorieSituation, string> = {
  enPoste: '#1565A0', enRecherche: '#C08A2E', enEtudes: '#4FB8D6', autre: '#9AA7B1', nonRenseigne: '#D3DAE0',
};
export const COULEURS_GENIES = ['#1565A0', '#C08A2E', '#4FB8D6', '#7A5BC7', '#D0648F'] as const;
const GRIS_AUTRES = '#9AA7B1';
const SEQUENCE_CARTE = ['#D6E8F3', '#7FB0D3', '#1565A0', '#012E45'];
const COULEUR_UNIQUE = '#1565A0';
const POLICE = 'Inter, system-ui, sans-serif';

/** Couleurs neutres des graphiques (texte, grille, fonds), selon le thème ; les couleurs de données ne changent pas. */
const NEUTRES = {
  clair: { texte: '#536C7D', texteFort: '#012E45', grille: '#E0E5E9', surface: '#FFFFFF', fondBarre: '#F1F4F6', fondCarte: '#EEF1F3', ombre: 'rgba(1, 67, 101, 0.12)' },
  sombre: { texte: '#A3B7C5', texteFort: '#E6EEF3', grille: '#23435A', surface: '#11283A', fondBarre: '#1A3448', fondCarte: '#1A3448', ombre: 'rgba(0, 0, 0, 0.45)' },
};
/** Lu dans un computed, il le fait recalculer au changement de thème. */
const n = () => NEUTRES[themeActif()];

const base = () => ({
  textStyle: { fontFamily: POLICE, color: n().texte },
  animationDuration: 400,
  aria: { enabled: false },
});
const infobulle = () => ({
  backgroundColor: n().surface,
  borderColor: n().grille,
  borderWidth: 1,
  padding: [8, 12],
  textStyle: { color: n().texteFort, fontFamily: POLICE, fontSize: 13 },
  extraCssText: `box-shadow: 0 4px 14px ${n().ombre}; border-radius: 8px;`,
});
const axe = () => ({
  axisLine: { lineStyle: { color: n().grille } },
  axisTick: { show: false },
  axisLabel: { color: n().texte, fontSize: 12 },
  splitLine: { lineStyle: { color: n().grille, type: 'dashed' as const } },
});

interface ParametreInfobulle { dataIndex: number; seriesIndex?: number; name?: string; data?: unknown }

function premier(parametres: unknown): ParametreInfobulle {
  return (Array.isArray(parametres) ? parametres[0] : parametres) as ParametreInfobulle;
}

/** Couleur fixe de chaque génie : l’ordre alphabétique de tous les génies, gris au-delà de cinq. */
export function couleursDesGenies(noms: readonly string[]): Map<string, string> {
  const tries = [...noms].sort((a, b) => a.localeCompare(b, 'fr'));
  return new Map(tries.map((nom, i) => [nom, COULEURS_GENIES[i] ?? GRIS_AUTRES]));
}

/** Barres horizontales empilées à 100 % : la situation des diplômés de chaque génie ou niveau. */
export function optionsRepartition(lignes: readonly RepartitionInsertion[]): OptionsGraphique {
  const part = (n: number | null, total: number | null) => (n === null || !total ? null : n / total);
  return {
    ...base(),
    legend: { top: 0, left: 0, icon: 'roundRect', itemWidth: 12, itemHeight: 12, textStyle: { color: n().texte, fontSize: 12 } },
    grid: { left: 8, right: 16, top: 40, bottom: 8, containLabel: true },
    tooltip: {
      ...infobulle(), trigger: 'axis', axisPointer: { type: 'shadow', shadowStyle: { color: 'rgba(1, 67, 101, 0.05)' } },
      formatter: (p: unknown) => {
        const ligne = lignes[premier(p).dataIndex];
        const details = CATEGORIES_SITUATION.map((c) =>
          `<span style="color:${COULEURS_SITUATION[c]}">●</span> ${LIBELLES_CATEGORIE[c]} : ${effectif(ligne[c])}`).join('<br>');
        return `<strong>${ligne.libelle}</strong> · ${effectif(ligne.total)} diplômés<br>${details}`
          + `<br>Taux d’insertion : <strong>${pourcentage(ligne.tauxInsertion)}</strong>`;
      },
    },
    xAxis: { type: 'value', max: 1, ...axe(), axisLabel: { ...axe().axisLabel, formatter: (v: number) => pourcentage(v) } },
    yAxis: {
      type: 'category', inverse: true, data: lignes.map((l) => l.libelle), ...axe(),
      axisLabel: {
        color: n().texteFort, fontSize: 12, width: 150, overflow: 'break',
        formatter: (libelle: string, i: number) => `${libelle}\n{taux|${pourcentage(lignes[i].tauxInsertion)} en poste}`,
        rich: { taux: { color: n().texte, fontSize: 11, lineHeight: 16 } },
      },
    },
    series: CATEGORIES_SITUATION.map((categorie) => ({
      type: 'bar', name: LIBELLES_CATEGORIE[categorie], stack: 'situation', barWidth: 18,
      color: COULEURS_SITUATION[categorie],
      itemStyle: { borderColor: n().surface, borderWidth: 1 },
      emphasis: { focus: 'series' },
      data: lignes.map((l) => part(l[categorie], l.total)),
    })),
  };
}

/** Colonnes d’une seule couleur : le nombre de premiers emplois par tranche de délai. */
export function optionsDelai(tranches: readonly CompteStatistique[]): OptionsGraphique {
  return {
    ...base(),
    grid: { left: 8, right: 8, top: 28, bottom: 8, containLabel: true },
    tooltip: {
      ...infobulle(), trigger: 'item',
      formatter: (p: unknown) => { const t = tranches[premier(p).dataIndex]; return `<strong>${t.libelle}</strong><br>${effectif(t.nombre)} diplômés`; },
    },
    xAxis: { type: 'category', data: tranches.map((t) => t.libelle), ...axe(),
      axisLabel: { ...axe().axisLabel, interval: 0, width: 80, overflow: 'break' } },
    yAxis: { type: 'value', minInterval: 1, ...axe(), axisLine: { show: false } },
    series: [{
      type: 'bar', color: COULEUR_UNIQUE, barMaxWidth: 44, itemStyle: { borderRadius: [4, 4, 0, 0] },
      label: { show: true, position: 'top', color: n().texteFort, fontWeight: 600, formatter: (p: ParametreInfobulle) => effectif(tranches[p.dataIndex].nombre) },
      data: tranches.map((t) => t.nombre),
    }],
  };
}

/** Barres horizontales triées : secteurs ou employeurs, une seule couleur, valeur au bout de la barre. */
export function optionsClassement(comptes: readonly CompteStatistique[], couleur = COULEUR_UNIQUE, unite = 'diplômés'): OptionsGraphique {
  return {
    ...base(),
    grid: { left: 8, right: 40, top: 8, bottom: 8, containLabel: true },
    tooltip: {
      ...infobulle(), trigger: 'item',
      formatter: (p: unknown) => { const c = comptes[premier(p).dataIndex]; return `<strong>${c.libelle}</strong><br>${effectif(c.nombre)} ${unite}`; },
    },
    xAxis: { type: 'value', minInterval: 1, show: false },
    yAxis: { type: 'category', inverse: true, data: comptes.map((c) => c.libelle), ...axe(),
      axisLine: { show: false }, axisLabel: { color: n().texteFort, fontSize: 12, width: 170, overflow: 'truncate' } },
    series: [{
      type: 'bar', color: couleur, barWidth: 14, itemStyle: { borderRadius: [0, 4, 4, 0] },
      showBackground: true, backgroundStyle: { color: n().fondBarre, borderRadius: [0, 4, 4, 0] },
      label: { show: true, position: 'right', color: n().texteFort, fontWeight: 600, formatter: (p: ParametreInfobulle) => effectif(comptes[p.dataIndex].nombre) },
      data: comptes.map((c) => c.nombre),
    }],
  };
}

/** Carte du monde : une seule teinte, du clair au foncé selon le nombre de diplômés en poste dans le pays. */
export function optionsCarte(pays: readonly CompteStatistique[]): OptionsGraphique {
  const max = Math.max(5, ...pays.map((p) => p.nombre ?? 0));
  return {
    ...base(),
    tooltip: {
      ...infobulle(), trigger: 'item',
      formatter: (p: unknown) => {
        const { name, data } = premier(p);
        const compte = data as { nombre?: number | null } | undefined;
        return `<strong>${nomPays(name ?? '')}</strong><br>${compte ? `${effectif(compte.nombre ?? null)} diplômés en poste` : 'Aucun diplômé recensé'}`;
      },
    },
    visualMap: {
      type: 'continuous', min: 0, max, left: 0, bottom: 0, itemWidth: 10, itemHeight: 90, calculable: false,
      text: [`${max} diplômés`, '0'], textStyle: { color: n().texte, fontSize: 11 }, inRange: { color: SEQUENCE_CARTE },
    },
    series: [{
      type: 'map', map: CARTE_MONDE, roam: false, top: 0, bottom: 0, left: 0, right: 0,
      nameProperty: 'name', selectedMode: false,
      itemStyle: { areaColor: n().fondCarte, borderColor: n().surface, borderWidth: 0.5 },
      emphasis: { label: { show: false }, itemStyle: { areaColor: '#A9782F' } },
      data: pays.map((p) => ({ name: p.cle, value: p.nombre ?? 2, nombre: p.nombre })),
    }],
  };
}

/**
 * Anneau : la part de chaque entrée (génie, cycle) parmi les diplômés, le total au centre. Une couleur fixe par
 * entrée ; une part vide n’est pas tracée.
 */
export function optionsAnneau(comptes: readonly CompteStatistique[], couleurs: Map<string, string>, total: number | null,
    unite = 'diplômés'): OptionsGraphique {
  const visibles = comptes.filter((c) => c.nombre !== null && c.nombre > 0);
  const somme = visibles.reduce((n, c) => n + (c.nombre ?? 0), 0);
  return {
    ...base(),
    tooltip: {
      ...infobulle(), trigger: 'item',
      formatter: (p: unknown) => {
        const c = visibles[premier(p).dataIndex];
        return `<strong>${c.libelle}</strong><br>${effectif(c.nombre)} ${unite} · ${pourcentage(somme ? (c.nombre ?? 0) / somme : null)}`;
      },
    },
    legend: {
      bottom: 0, left: 'center', icon: 'roundRect', itemWidth: 12, itemHeight: 12, itemGap: 14,
      textStyle: { color: n().texteFort, fontSize: 12 },
      formatter: (nom: string) => {
        const c = visibles.find((v) => v.libelle === nom);
        // « Génie Civil » devient « Civil » : la légende reste courte ; l’infobulle garde le nom complet.
        return `${nom.replace(/^Génie\s+/i, '')} · ${pourcentage(somme && c ? (c.nombre ?? 0) / somme : null)}`;
      },
    },
    title: {
      text: effectif(total), subtext: unite, left: 'center', top: '30%',
      textStyle: { color: n().texteFort, fontFamily: POLICE, fontSize: 22, fontWeight: 700 },
      subtextStyle: { color: n().texte, fontFamily: POLICE, fontSize: 12 }, itemGap: 2,
    },
    series: [{
      type: 'pie', radius: ['46%', '68%'], center: ['50%', '38%'], padAngle: 1,
      itemStyle: { borderColor: n().surface, borderWidth: 2, borderRadius: 4 },
      label: { show: false }, labelLine: { show: false },
      data: visibles.map((c) => ({ name: c.libelle, value: c.nombre, itemStyle: { color: couleurs.get(c.libelle) ?? GRIS_AUTRES } })),
    }],
  };
}

/** Couleurs des contrats, dans l’ordre des piles : cinq teintes validées puis deux gris. */
const COULEURS_CONTRAT: Record<string, string> = {
  CDI: '#1565A0', CDD: '#C08A2E', FONCTION_PUBLIQUE: '#4FB8D6', FREELANCE: '#7A5BC7', ENTREPRENEUR: '#D0648F',
  STAGE: '#9AA7B1', NON_RENSEIGNE: '#D3DAE0',
};

/** Barres horizontales à 100 % : la répartition des contrats dans chacun des principaux secteurs. */
export function optionsContratsParSecteur(secteurs: readonly ContratsDuSecteur[]): OptionsGraphique {
  const contrats = Object.keys(COULEURS_CONTRAT).filter((cle) => secteurs.some((s) => s.contrats.some((c) => c.cle === cle)));
  const libelle = (cle: string) => secteurs.flatMap((s) => s.contrats).find((c) => c.cle === cle)?.libelle ?? cle;
  const nombre = (s: ContratsDuSecteur, cle: string) => s.contrats.find((c) => c.cle === cle)?.nombre ?? null;
  return {
    ...base(),
    legend: { top: 0, left: 0, icon: 'roundRect', itemWidth: 12, itemHeight: 12, textStyle: { color: n().texte, fontSize: 12 } },
    grid: { left: 8, right: 16, top: 48, bottom: 8, containLabel: true },
    tooltip: {
      ...infobulle(), trigger: 'axis', axisPointer: { type: 'shadow', shadowStyle: { color: 'rgba(1, 67, 101, 0.05)' } },
      formatter: (p: unknown) => {
        const s = secteurs[premier(p).dataIndex];
        return `<strong>${s.libelle}</strong> · ${effectif(s.total)} en poste<br>`
          + s.contrats.map((c) => `<span style="color:${COULEURS_CONTRAT[c.cle]}">●</span> ${c.libelle} : ${effectif(c.nombre)}`).join('<br>');
      },
    },
    xAxis: { type: 'value', max: 1, ...axe(), axisLabel: { ...axe().axisLabel, formatter: (v: number) => pourcentage(v) } },
    yAxis: { type: 'category', inverse: true, data: secteurs.map((s) => s.libelle), ...axe(),
      axisLabel: { color: n().texteFort, fontSize: 12, width: 150, overflow: 'break' } },
    series: contrats.map((cle) => ({
      type: 'bar', name: libelle(cle), stack: 'contrats', barWidth: 16, color: COULEURS_CONTRAT[cle],
      itemStyle: { borderColor: n().surface, borderWidth: 1 }, emphasis: { focus: 'series' },
      data: secteurs.map((s) => { const n = nombre(s, cle); return n === null || !s.total ? null : n / s.total; }),
    })),
  };
}

/** Largeur d’une promotion dans la parité : deux barres de 30 px et leurs marges ; au-delà, le graphique défile. */
export const LARGEUR_PROMOTION_PARITE_REM = 6;

/** Couleurs de la parité, validées comme paire voisine ; elles ne reprennent aucun code genré. */
const COULEURS_PARITE = { femmes: '#C08A2E', hommes: '#1565A0' } as const;

/**
 * Colonnes côte à côte de la part de femmes et d’hommes par promotion, avec un repère à 50 %. Chaque barre porte son
 * pourcentage ; une promotion sans genre renseigné reste vide.
 */
export function optionsParite(lignes: readonly PariteInsertion[]): OptionsGraphique {

  const part = (l: PariteInsertion, femmes: boolean) => (l.partFemmes === null ? null : femmes ? l.partFemmes : 1 - l.partFemmes);
  return {
    ...base(),
    legend: { top: 0, left: 0, icon: 'roundRect', itemWidth: 12, itemHeight: 12, textStyle: { color: n().texte, fontSize: 12 } },
    grid: { left: 8, right: 16, top: 40, bottom: 8, containLabel: true },
    tooltip: {
      ...infobulle(), trigger: 'axis', axisPointer: { type: 'shadow', shadowStyle: { color: 'rgba(1, 67, 101, 0.05)' } },
      formatter: (p: unknown) => {
        const l = lignes[premier(p).dataIndex];
        return `<strong>${l.libelle}</strong><br>Femmes : ${effectif(l.femmes)} · Hommes : ${effectif(l.hommes)}`
          + `<br>Part de femmes : <strong>${pourcentage(l.partFemmes)}</strong>`
          + (l.nonRenseigne ? `<br>Genre non renseigné : ${effectif(l.nonRenseigne)}` : '');
      },
    },
    xAxis: { type: 'category', data: lignes.map((l) => l.cle), ...axe(), splitLine: { show: false } },
    yAxis: { type: 'value', max: 1, ...axe(), axisLine: { show: false },
      axisLabel: { ...axe().axisLabel, formatter: (v: number) => pourcentage(v) } },
    series: [
      {
        type: 'bar', name: 'Femmes', color: COULEURS_PARITE.femmes, barWidth: 30, barGap: '8%',
        itemStyle: { borderRadius: [4, 4, 0, 0] },
        label: { show: true, position: 'top', color: n().texteFort, fontSize: 11, fontWeight: 600,
          formatter: (p: ParametreInfobulle) => pourcentage(part(lignes[p.dataIndex], true)) },
        markLine: { silent: true, symbol: 'none', label: { show: false }, lineStyle: { color: n().texteFort, type: 'dashed', width: 1 },
          data: [{ yAxis: 0.5 }] },
        data: lignes.map((l) => part(l, true)),
      },
      {
        type: 'bar', name: 'Hommes', color: COULEURS_PARITE.hommes, barWidth: 30,
        itemStyle: { borderRadius: [4, 4, 0, 0] },
        label: { show: true, position: 'top', color: n().texteFort, fontSize: 11, fontWeight: 600,
          formatter: (p: ParametreInfobulle) => pourcentage(part(lignes[p.dataIndex], false)) },
        data: lignes.map((l) => part(l, false)),
      },
    ],
  };
}

const SECTEURS_DANS_L_ANNEAU = 5;

/** Les secteurs d’un génie pour l’anneau : les cinq premiers, puis « Autres secteurs » et « Non renseigné ». */
export function secteursPourAnneau(secteurs: readonly CompteStatistique[]): { comptes: CompteStatistique[]; couleurs: Map<string, string> } {
  const connus = secteurs.filter((s) => s.cle !== 'NON_RENSEIGNE');
  const premiers = connus.slice(0, SECTEURS_DANS_L_ANNEAU);
  const autres = connus.slice(SECTEURS_DANS_L_ANNEAU).reduce((n, s) => n + (s.nombre ?? 0), 0);
  const nonRenseigne = secteurs.find((s) => s.cle === 'NON_RENSEIGNE');
  const comptes = [...premiers,
    ...(autres > 0 ? [{ cle: 'AUTRES', libelle: 'Autres secteurs', nombre: autres }] : []),
    ...(nonRenseigne ? [nonRenseigne] : [])];
  const couleurs = new Map<string, string>(premiers.map((s, i) => [s.libelle, COULEURS_GENIES[i]]));
  couleurs.set('Autres secteurs', GRIS_AUTRES);
  if (nonRenseigne) couleurs.set(nonRenseigne.libelle, '#D3DAE0');
  return { comptes, couleurs };
}
