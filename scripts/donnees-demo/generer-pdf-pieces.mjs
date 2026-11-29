// PDF de démonstration pour les pièces jointes déclarées en base (mobilités, partenariats…).
// Lit sur l'entrée standard des lignes « dossier<TAB>nom_stocke<TAB>nom_affiche » (requête de charger.sh) et écrit
// <dossier-de-sortie>/<dossier>/<nom_stocke> : une page A4 qui porte le nom affiché de la pièce.
// Usage : node generer-pdf-pieces.mjs <dossier-de-sortie> < liste.tsv
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';

const racine = process.argv[2];
if (!racine) throw new Error('Usage : node generer-pdf-pieces.mjs <dossier-de-sortie> < liste.tsv');

// Police standard Helvetica (WinAnsi) : les accents latins passent en latin1, le reste est remplacé.
const texte = (t) => Buffer.from(t.normalize('NFC').replace(/[’‘]/g, "'").replace(/[—–]/g, '-').replace(/[^\x00-\xff]/g, '?')
  .replace(/\\/g, '\\\\').replace(/\(/g, '\\(').replace(/\)/g, '\\)'), 'latin1');

function pdf(lignes) {
  const flux = Buffer.concat([Buffer.from('BT /F1 16 Tf 72 760 Td 24 TL '),
    ...lignes.flatMap((l) => [Buffer.from('('), texte(l), Buffer.from(") ' ")]), Buffer.from('ET')]);
  const objets = ['<< /Type /Catalog /Pages 2 0 R >>', '<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
    '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>',
    null, '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>'];
  const morceaux = [Buffer.from('%PDF-1.4\n')];
  let taille = morceaux[0].length;
  const positions = [];
  objets.forEach((o, i) => {
    const corps = o === null ? Buffer.concat([Buffer.from(`<< /Length ${flux.length} >>\nstream\n`), flux, Buffer.from('\nendstream')]) : Buffer.from(o);
    const bloc = Buffer.concat([Buffer.from(`${i + 1} 0 obj\n`), corps, Buffer.from('\nendobj\n')]);
    positions.push(taille); morceaux.push(bloc); taille += bloc.length;
  });
  morceaux.push(Buffer.from(`xref\n0 6\n0000000000 65535 f \n${positions.map((p) => `${String(p).padStart(10, '0')} 00000 n \n`).join('')}`
    + `trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n${taille}\n%%EOF\n`));
  return Buffer.concat(morceaux);
}

let nombre = 0;
for (const ligne of readFileSync(0, 'utf8').split('\n')) {
  if (!ligne.trim()) continue;
  const [dossier, nomStocke, nomAffiche] = ligne.replace(/\r$/, '').split('\t');
  const cible = join(racine, dossier, nomStocke);
  mkdirSync(dirname(cible), { recursive: true });
  writeFileSync(cible, pdf([nomAffiche.replace(/\.pdf$/, ''), '', 'Document de démonstration - EPT Alumni', 'Aucune donnée réelle.']));
  nombre += 1;
}
console.log(`${nombre} pièces PDF`);
