import type { EChartsCoreOption } from 'echarts/core';
import type { FeatureCollection } from 'geojson';
import type { Topology } from 'topojson-specification';

export type OptionsGraphique = EChartsCoreOption;
export type Echarts = typeof import('echarts/core');

let chargement: Promise<Echarts> | null = null;

/** ECharts n’est chargé qu’à la première page de statistiques, avec les seuls graphiques utilisés (rendu SVG). */
export function chargerEcharts(): Promise<Echarts> {
  chargement ??= Promise.all([
    import('echarts/core'), import('echarts/charts'), import('echarts/components'), import('echarts/renderers'),
  ]).then(([echarts, graphiques, composants, rendus]) => {
    echarts.use([
      graphiques.BarChart, graphiques.LineChart, graphiques.MapChart, graphiques.PieChart,
      composants.GridComponent, composants.TooltipComponent, composants.LegendComponent, composants.TitleComponent,
      composants.VisualMapComponent, composants.AriaComponent, rendus.SVGRenderer,
    ]);
    return echarts;
  });
  return chargement;
}

/** Noms anglais de la carte (Natural Earth) qui diffèrent de ceux d’Intl. */
const NOMS_CARTE: Record<string, string> = {
  US: 'United States of America', CD: 'Dem. Rep. Congo', CF: 'Central African Rep.', DO: 'Dominican Rep.',
  GQ: 'Eq. Guinea', SZ: 'eSwatini', BA: 'Bosnia and Herz.', MK: 'Macedonia', SS: 'S. Sudan', CZ: 'Czechia',
  CI: 'Côte d\'Ivoire', CG: 'Congo', EH: 'W. Sahara', KR: 'South Korea', KP: 'North Korea', RU: 'Russia',
  LA: 'Laos', VN: 'Vietnam', SY: 'Syria', IR: 'Iran', TZ: 'Tanzania', BO: 'Bolivia', VE: 'Venezuela',
  MD: 'Moldova', PS: 'Palestine', BN: 'Brunei', TW: 'Taiwan', TL: 'Timor-Leste', SB: 'Solomon Is.',
  FK: 'Falkland Is.', MM: 'Myanmar', GM: 'Gambia', BS: 'Bahamas', TR: 'Turkey', CV: 'Cabo Verde',
};

export const CARTE_MONDE = 'monde';
let carte: Promise<void> | null = null;

/**
 * Enregistre la carte du monde (world-atlas, servie dans /cartes) en nommant chaque pays par son code ISO à deux
 * lettres, celui que renvoie l’API.
 */
export function enregistrerCarteMonde(echarts: Echarts): Promise<void> {
  carte ??= Promise.all([
    fetch('/cartes/countries-110m.json').then((reponse) => reponse.json() as Promise<Topology>),
    import('topojson-client'),
  ]).then(([topologie, topojson]) => {
    const anglais = new Intl.DisplayNames(['en'], { type: 'region' });
    const codeParNom = new Map<string, string>();
    for (let i = 65; i <= 90; i++) {
      for (let j = 65; j <= 90; j++) {
        const code = String.fromCharCode(i, j);
        const nom = NOMS_CARTE[code] ?? anglais.of(code);
        if (nom && nom !== code) codeParNom.set(nom, code);
      }
    }
    const pays = topojson.feature(topologie, topologie.objects['countries']) as unknown as FeatureCollection;
    for (const entite of pays.features) {
      const nom = String(entite.properties?.['name'] ?? '');
      entite.properties = { name: codeParNom.get(nom) ?? nom };
    }
    echarts.registerMap(CARTE_MONDE, pays as unknown as Parameters<Echarts['registerMap']>[1]);
  }).catch((erreur: unknown) => {
    carte = null;
    throw erreur;
  });
  return carte;
}
