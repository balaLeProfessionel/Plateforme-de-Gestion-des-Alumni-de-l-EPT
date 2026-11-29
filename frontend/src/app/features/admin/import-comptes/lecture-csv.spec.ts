import { lireCsvComptes } from './lecture-csv';

describe('lireCsvComptes', () => {
  it('lit un export de tableur français, colonnes dans le désordre et accents dans les en-têtes', () => {
    const lecture = lireCsvComptes('\uFEFFNom;Prénom;E-mail;Filière;Année entrée;Sexe;Nationalité\r\nDiop;Awa;Awa.Diop@EPT.sn;"Génie civil; option eau";2026;F;Sénégal\r\n\r\n');
    expect(lecture.erreur).toBeNull();
    expect(lecture.lignes).toEqual([{
      numero: 1, prenom: 'Awa', nom: 'Diop', email: 'awa.diop@ept.sn', filiere: 'Génie civil; option eau',
      anneeEntree: 2026, anneeSortie: null, classe: null, genre: 'F', nationalite: 'Sénégal', probleme: null,
    }]);
  });

  it('accepte la virgule et signale chaque ligne à corriger', () => {
    const lecture = lireCsvComptes([
      'prenom,nom,email,annee_entree,genre,nationalite',
      'Awa,Diop,awa@ept.sn,2026,F,SN',
      ',Sow,binta@ept.sn,2026,F,SN',
      'Coumba,Fall,pas-une-adresse,2026,F,SN',
      'Dame,Ka,awa@ept.sn,2026,H,SN',
      'Eva,Ndiaye,eva@ept.sn,26,F,SN',
      'Fodé,Camara,fode@ept.sn,2026,X,GN',
      'Gora,Sarr,gora@ept.sn,2026,H,',
    ].join('\n'));
    expect(lecture.lignes.map((ligne) => ligne.probleme)).toEqual([
      null, 'Prénom ou nom manquant.', 'Adresse e-mail invalide.', 'Adresse en double dans le fichier.', 'Année invalide.',
      'Genre : indiquez F ou H.', 'Nationalité manquante : indiquez un pays (SN, Sénégal…).',
    ]);
  });

  it('garde un champ entre guillemets qui contient un retour à la ligne', () => {
    const lecture = lireCsvComptes('prenom;nom;email;filiere;genre;nationalite\r\nAwa;Diop;awa@ept.sn;"Génie civil\r\noption eau";F;SN\r\nBinta;Sow;binta@ept.sn;GIT;F;ML\r\n');
    expect(lecture.lignes.map((ligne) => [ligne.prenom, ligne.filiere, ligne.probleme])).toEqual([
      ['Awa', 'Génie civil\r\noption eau', null], ['Binta', 'GIT', null],
    ]);
  });

  it('refuse un fichier sans les colonnes obligatoires ou vide', () => {
    expect(lireCsvComptes('prenom;filiere\nAwa;GIT').erreur).toBe('Colonnes obligatoires absentes : nom, e-mail.');
    expect(lireCsvComptes('prenom;nom;email').erreur).toContain('au moins un compte');
  });

  it('lit la colonne classe telle qu’écrite, le serveur l’interprète', () => {
    const lecture = lireCsvComptes('prenom;nom;email;classe\nAwa;Diop;awa@ept.sn;DIC 2\nBinta;Sow;binta@ept.sn;\n');
    expect(lecture.lignes.map((ligne) => ligne.classe)).toEqual(['DIC 2', null]);
  });
});
