// Données de démonstration du module Offres d'emploi : offres gérées par les organismes (tous les états côté
// recruteur et côté école), offres relayées par les membres, candidatures, historiques, CV et signalements.
// Usage : node generer-sql-emploi.mjs <dossier-de-sortie>
//   Lit en base les membres et organismes déjà chargés (charger.sh), puis écrit :
//   - <sortie>/donnees.sql : retire ce qui a déjà été ajouté puis recharge tout (une transaction) ;
//   - <sortie>/fichiers/documents/cv/*.pdf : les CV, à déposer dans le dossier des fichiers de l'API.
// Commande psql : PSQL_COMMANDE (par défaut, conteneur alumni-db de la pile de développement).
// Tout identifiant ajouté commence par « de300000- » : le nettoyage s'appuie dessus. Aucune table ni colonne créée.
import { execFileSync } from 'node:child_process';
import { mkdirSync, rmSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

const SORTIE = process.argv[2];
if (!SORTIE) throw new Error('Usage : node generer-sql-emploi.mjs <dossier-de-sortie>');
const PREFIXE = 'de300000';
const DOSSIER_CV = join(SORTIE, 'fichiers', 'documents', 'cv');
const [PSQL, ...PSQL_ARGS] = (process.env.PSQL_COMMANDE || 'docker exec -i alumni-db psql -U root -d alumni_db').split(' ');

const psql = (sql) => execFileSync(PSQL, [...PSQL_ARGS, '-At', '-F', '|', '-c', sql], { encoding: 'utf8' })
  .trim().split('\n').filter(Boolean).map((l) => l.split('|'));

const NETTOYAGE = `BEGIN;
DELETE FROM reponse_candidature_emploi WHERE id::text LIKE '${PREFIXE}-%' OR candidature_id::text LIKE '${PREFIXE}-%';
DELETE FROM historique_candidature_emploi WHERE id::text LIKE '${PREFIXE}-%' OR candidature_id::text LIKE '${PREFIXE}-%';
DELETE FROM candidature_emploi WHERE id::text LIKE '${PREFIXE}-%' OR offre_id::text LIKE '${PREFIXE}-%';
DELETE FROM signalement_offre_emploi WHERE offre_id::text LIKE '${PREFIXE}-%';
DELETE FROM question_offre_emploi WHERE offre_id::text LIKE '${PREFIXE}-%';
DELETE FROM offre_emploi_filiere WHERE offre_id::text LIKE '${PREFIXE}-%';
DELETE FROM offre_emploi_competence WHERE offre_id::text LIKE '${PREFIXE}-%';
DELETE FROM offre_emploi WHERE id::text LIKE '${PREFIXE}-%';
COMMIT;
`;

// ---------- Référentiels lus en base ----------
// Comptes de démonstration qui tiennent les rôles principaux (voir demo/README.md).
const DEMO = '@demo.ept-alumni.invalid';
const ROLES = { admin: 'admin', alumni: 'ibrahima.faye', etudiant: 'aida.sene', 'etudiant-tc2': 'aliou.camara', 'etudiant-dic2': 'penda.drame' };
const membre = (email) => {
  const [ligne] = psql(`select id, prenom, nom from utilisateur where email = '${email}'`);
  if (!ligne) throw new Error(`compte de démonstration absent : ${email}`);
  const [id, prenom, nom] = ligne;
  return { id, prenom, nom };
};
const parEmail = Object.fromEntries(Object.entries(ROLES).map(([cle, local]) => [cle, membre(local + DEMO)]));
const reserves = Object.values(ROLES).map((local) => `'${local}${DEMO}'`).join(', ');
const vivier = (role, n) => psql(`select id, prenom, nom from utilisateur where role='${role}' and email like '%${DEMO}'
  and email not in (${reserves}) and prenom is not null order by email limit ${n}`).map(([id, prenom, nom]) => ({ id, prenom, nom }));
const etudiants = vivier('ETUDIANT', 40);
const alumnis = vivier('ALUMNI', 40);
const personnels = vivier('PERSONNEL', 6);
const organismes = Object.fromEntries(psql(`select o.nom, o.id, (select u.id from utilisateur u where u.organisme_id = o.id order by u.email limit 1)
  from organisme o`).map(([nom, id, auteur]) => [nom, { id, auteur: auteur || null }]));
const enAttente = psql(`select o.nom from organisme o where o.statut_validation = 'EN_ATTENTE' and o.nom <> 'Cash Rapide Afrique'
  and exists (select 1 from utilisateur u where u.organisme_id = o.id) order by o.nom`).map(([n]) => n);
if (!enAttente.length) throw new Error('aucun organisme en attente : charger donnees-demo-emploi-organismes.sql avant');
const filieres = Object.fromEntries(psql(`select cle, id from filiere where active`));
const FIL = { info: 'genie informatique et telecommunications', civil: 'genie civil', meca: 'genie electromecanique',
  indus: 'genie industriel', aero: 'genie aeronautique et aerospatial' };
const admin = parEmail.admin.id;
const qui = (cle) => {
  if (parEmail[cle]) return parEmail[cle];
  const [type, n] = [cle[0], Number(cle.slice(1))];
  const liste = { e: etudiants, a: alumnis, p: personnels }[type];
  if (!liste?.[n]) throw new Error(`membre inconnu : ${cle}`);
  return liste[n];
};
const org = (nom) => { if (!organismes[nom]?.auteur) throw new Error(`organisme sans compte : ${nom}`); return organismes[nom]; };
// Même clé que le serveur (CompetencesLanguesService.cle) : sans accents, en minuscules.
const cleCompetence = (libelle) => libelle.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase()
  .replace(/[^a-z0-9+#.]+/g, ' ').trim().replace(/\s+/g, ' ');

// ---------- Outils SQL ----------
let compteur = 0;
const uuid = () => `${PREFIXE}-0000-4000-8000-${(++compteur).toString(16).padStart(12, '0')}`;
const txt = (v) => (v === null || v === undefined ? 'NULL' : `'${String(v).replace(/'/g, "''")}'`);
const ilYa = (jours, heures = 0) => `now() - interval '${jours} days ${heures} hours'`;
const dansJours = (j) => `current_date + ${j}`;
const lignes = [];
const sql = (s) => lignes.push(s);

// ---------- Rédaction ----------
function description(o) {
  const parties = [o.intro];
  if (o.missions) parties.push(`Vos missions :\n${o.missions.map((m) => `- ${m}`).join('\n')}`);
  if (o.profil) parties.push(`Profil recherché :\n${o.profil.map((m) => `- ${m}`).join('\n')}`);
  if (o.offre) parties.push(o.offre);
  return parties.join('\n\n');
}
const LETTRES = [
  'Madame, Monsieur,\n\nDiplômé·e de l’EPT, je souhaite mettre mon expérience au service de votre équipe. Mes projets récents m’ont appris à livrer vite sans négliger la qualité, et votre offre correspond exactement à ce que je cherche.\n\nJe reste disponible pour un échange.\n\nCordialement.',
  'Bonjour,\n\nVotre offre a retenu mon attention : j’y retrouve les sujets sur lesquels je travaille depuis deux ans. Je serais ravi·e d’en discuter avec vous.\n\nBien à vous.',
  'Madame, Monsieur,\n\nÉlève ingénieur·e en dernière année, je cherche un premier poste où apprendre auprès d’une équipe exigeante. Mon stage de fin d’études m’a donné de solides bases sur votre domaine.\n\nRespectueusement.',
];
const NOTES = ['Très bon profil, à recontacter vite.', 'Expérience un peu courte, mais motivation évidente.', 'Entretien prévu mardi 10 h avec l’équipe technique.',
  'Prétentions salariales au-dessus de la grille.', 'Recommandé par un ancien de la promo 2019.', null, null];

// ---------- Offres ----------
// statut : PUBLIEE (par défaut), SOUMISE, REFUSEE, RETIREE ; exp : jours avant expiration (négatif : expirée) ; pub : publiée il y a n jours.
// cands : [membre, statut final, envoyée il y a n jours, options] ; options.chemin force les étapes, options.cvEfface, options.lettre.
const offres = [];
const geree = (o) => offres.push({ mode: 'GEREE', ...o });
const relayee = (o) => offres.push({ mode: 'RELAYEE', ...o });

// — Dakar Cloud Services (compte dakar-cloud) : tous les états côté recruteur —
geree({ org: 'Dakar Cloud Services', titre: 'Ingénieur·e DevOps confirmé·e', type: 'CDI', lieu: 'Dakar, Plateau', exp: 40, pub: 12, lettre: true,
  comp: ['Kubernetes', 'Terraform', 'GitLab CI', 'Linux', 'Prometheus'], fil: ['info'],
  intro: 'Dakar Cloud Services héberge les plateformes de plusieurs banques et opérateurs de la sous-région. Nous renforçons l’équipe Plateforme qui fait tourner nos clusters Kubernetes en production.',
  missions: ['Automatiser le déploiement de nos 40 services avec Terraform et GitLab CI', 'Tenir l’astreinte de production (une semaine sur six)', 'Faire progresser l’observabilité : métriques, journaux, alertes', 'Accompagner les équipes de développement sur les bonnes pratiques'],
  profil: ['3 ans d’expérience en exploitation ou en DevOps', 'Aisance sous Linux et avec les conteneurs', 'Anglais technique lu et écrit'],
  offre: 'Salaire selon profil, mutuelle familiale, deux jours de télétravail par semaine et budget de certification.',
  questions: [{ intitule: 'Décrivez un incident de production que vous avez résolu.', type: 'TEXTE', obligatoire: true },
    { intitule: 'Êtes-vous disponible sous un mois ?', type: 'OUI_NON', obligatoire: true }],
  cands: [['etudiant', 'ENTRETIEN', 10], ['alumni', 'PRESELECTIONNEE', 9], ['a1', 'RECUE', 1], ['a2', 'RECUE', 2], ['e3', 'RECUE', 0],
    ['a4', 'PRESELECTIONNEE', 8], ['a5', 'ENTRETIEN', 11], ['a6', 'RETENUE', 11], ['e7', 'NON_RETENUE', 9, { chemin: ['RECUE', 'NON_RETENUE'] }],
    ['a8', 'NON_RETENUE', 10, { chemin: ['RECUE', 'PRESELECTIONNEE', 'ENTRETIEN', 'NON_RETENUE'] }], ['e9', 'RETIREE', 7]] });
geree({ org: 'Dakar Cloud Services', titre: 'Stage — Ingénieur·e données', type: 'STAGE', lieu: 'Dakar, Plateau', exp: 25, pub: 3,
  comp: ['Python', 'SQL', 'Apache Spark'], fil: ['info', 'indus'],
  intro: 'Stage de fin d’études de six mois au sein de l’équipe Données : vous construirez les flux qui alimentent nos tableaux de bord clients.',
  missions: ['Écrire et tester des traitements Spark', 'Modéliser l’entrepôt de données', 'Documenter les jeux de données'], profil: ['Élève ingénieur·e en dernière année', 'Bases solides en SQL'],
  offre: 'Gratification mensuelle, possibilité d’embauche à l’issue du stage.',
  questions: [{ intitule: 'Date de début souhaitée', type: 'TEXTE', obligatoire: false }],
  cands: [['etudiant-tc2', 'RECUE', 1], ['e10', 'RECUE', 2], ['e11', 'RECUE', 0]] });
geree({ org: 'Dakar Cloud Services', titre: 'Administrateur·rice systèmes Linux', type: 'CDD', lieu: 'Thiès', exp: 20, pub: 35, cloture: 4,
  comp: ['Linux', 'Ansible', 'Bash'], fil: ['info'],
  intro: 'CDD de 12 mois pour accompagner la migration de notre second centre de données, à Thiès.',
  missions: ['Installer et durcir les serveurs', 'Automatiser la configuration avec Ansible', 'Rédiger les procédures d’exploitation'], profil: ['Première expérience en administration Linux'],
  cands: [['alumni', 'RETENUE', 30], ['a12', 'NON_RETENUE', 29, { chemin: ['RECUE', 'PRESELECTIONNEE', 'NON_RETENUE'] }], ['a13', 'NON_RETENUE', 28, { chemin: ['RECUE', 'NON_RETENUE'], cloture: true }],
    ['e12', 'NON_RETENUE', 27, { chemin: ['RECUE', 'PRESELECTIONNEE', 'NON_RETENUE'], cloture: true }]] });
geree({ org: 'Dakar Cloud Services', titre: 'Développeur·se Java / Spring Boot', type: 'CDI', lieu: 'Dakar, Mermoz', exp: -6, pub: 70,
  comp: ['Java', 'Spring Boot', 'PostgreSQL'], fil: ['info'],
  intro: 'Offre expirée : le délai de candidature est passé, les candidatures reçues restent à traiter.',
  missions: ['Développer les API de notre console client', 'Écrire des tests automatisés'], profil: ['2 ans d’expérience en Java'],
  cands: [['etudiant', 'NON_RETENUE', 60, { chemin: ['RECUE', 'NON_RETENUE'] }], ['a14', 'PRESELECTIONNEE', 55], ['a15', 'RECUE', 50]] });
geree({ org: 'Dakar Cloud Services', titre: 'Chef·fe de projet infrastructure', type: 'CDI', lieu: 'Dakar', exp: 30, pub: 40, statut: 'RETIREE', retireeIlYa: 5,
  comp: ['Gestion de projet', 'ITIL'], intro: 'Poste pourvu en interne : l’offre a été retirée par l’organisme.',
  cands: [['a16', 'NON_RETENUE', 30, { chemin: ['RECUE', 'PRESELECTIONNEE', 'NON_RETENUE'], cloture: true }], ['a17', 'NON_RETENUE', 25, { chemin: ['RECUE', 'NON_RETENUE'], cloture: true }]] });
geree({ org: 'Dakar Cloud Services', titre: 'Technicien·ne support niveau 2', type: 'CDD', lieu: 'Dakar', exp: 15, pub: 20, statut: 'RETIREE', retireeIlYa: 2,
  motif: 'Offre en double avec « Support client niveau 2 » publiée le même jour.', intro: 'Offre retirée par l’école (doublon).',
  cands: [['e13', 'NON_RETENUE', 15, { chemin: ['RECUE', 'NON_RETENUE'], cloture: true, parEcole: true }]] });
geree({ org: 'Dakar Cloud Services', titre: 'Architecte cloud', type: 'CDI', lieu: 'Dakar ou télétravail', exp: 60, pub: 0, comp: ['AWS', 'Kubernetes', 'Architecture logicielle'], fil: ['info'],
  intro: 'Publiée aujourd’hui : aucune candidature pour l’instant.', missions: ['Concevoir les architectures de nos nouveaux clients', 'Encadrer deux ingénieurs'], profil: ['7 ans d’expérience dont 3 en architecture'], cands: [] });
geree({ org: 'Dakar Cloud Services', titre: 'Alternance — Réseaux et sécurité', type: 'STAGE', lieu: 'Thiès', exp: 3, pub: 26, comp: ['Réseaux', 'Cybersécurité'], fil: ['info'],
  intro: 'Les candidatures ferment dans trois jours.', cands: [['etudiant-dic2', 'RECUE', 6], ['e14', 'PRESELECTIONNEE', 12]] });
geree({ org: 'Dakar Cloud Services', titre: 'Ingénieur·e sécurité offensive', type: 'CDI', lieu: 'Dakar', exp: 30, pub: 15, statut: 'REFUSEE',
  motif: 'La description ne précise ni les missions ni le lieu exact : merci de la compléter avant de la soumettre à nouveau.', intro: 'Offre refusée par l’école lors de la vérification.', cands: [] });

// — Autres organismes : variété de contrats, de lieux et de candidatures des comptes de démo —
geree({ org: 'Sahel Numérique', titre: 'Développeur·se mobile Flutter', type: 'CDI', lieu: 'Saint-Louis', exp: 35, pub: 9, comp: ['Flutter', 'Dart', 'Firebase'], fil: ['info'],
  intro: 'Sahel Numérique conçoit des applications pour les collectivités du nord du pays.', missions: ['Développer l’application citoyenne de la ville', 'Publier sur Android et iOS'],
  cands: [['etudiant', 'RETIREE', 8], ['alumni', 'RECUE', 3], ['a18', 'ENTRETIEN', 8, { chemin: ['RECUE', 'ENTRETIEN'] }]] });
geree({ org: 'Sahel Numérique', titre: 'Chargé·e de données ouvertes', type: 'CDD', lieu: 'Saint-Louis', exp: -20, pub: 90,
  intro: 'Ancienne offre : le CV des candidats a été effacé après la durée de conservation.',
  cands: [['etudiant', 'NON_RETENUE', 85, { chemin: ['RECUE', 'PRESELECTIONNEE', 'NON_RETENUE'], cvEfface: true }], ['alumni', 'RETENUE', 84, { cvEfface: true }]] });
geree({ org: 'Teranga Télécom', titre: 'Ingénieur·e radio 5G', type: 'CDI', lieu: 'Dakar, Almadies', exp: 45, pub: 6, comp: ['5G', 'Radio', 'Planification réseau'], fil: ['info', 'meca'],
  intro: 'Teranga Télécom déploie son réseau 5G à Dakar et Thiès.', missions: ['Planifier les nouveaux sites', 'Optimiser la couverture'], profil: ['Ingénieur télécom, débutant accepté'],
  questions: [{ intitule: 'Avez-vous le permis B ?', type: 'OUI_NON', obligatoire: true }],
  cands: [['etudiant', 'PRESELECTIONNEE', 5], ['alumni', 'NON_RETENUE', 6, { chemin: ['RECUE', 'NON_RETENUE'] }], ['a19', 'RECUE', 1], ['a20', 'RECUE', 2]] });
geree({ org: 'Jàmm Pay', titre: 'Développeur·se back-end paiements', type: 'CDI', lieu: 'Dakar', exp: 28, pub: 18, comp: ['Node.js', 'PostgreSQL', 'Sécurité des paiements'], fil: ['info'],
  intro: 'Jàmm Pay traite chaque jour plus de 200 000 paiements mobiles.', cands: [['etudiant', 'RETENUE', 17], ['a21', 'NON_RETENUE', 16, { chemin: ['RECUE', 'PRESELECTIONNEE', 'ENTRETIEN', 'NON_RETENUE'] }]] });
geree({ org: 'Cap-Vert Construction', titre: 'Ingénieur·e travaux bâtiment', type: 'CDD', lieu: 'Diamniadio', exp: 22, pub: 10, comp: ['Conduite de travaux', 'AutoCAD', 'Béton armé'], fil: ['civil'],
  intro: 'Chantier d’un ensemble de 120 logements à Diamniadio.', missions: ['Suivre l’avancement et la qualité', 'Coordonner les sous-traitants'], profil: ['Génie civil, 2 ans de chantier'],
  cands: [['alumni', 'ENTRETIEN', 9], ['a22', 'RECUE', 4], ['a23', 'PRESELECTIONNEE', 7]] });
geree({ org: 'Ciments de la Petite Côte', titre: 'Ingénieur·e maintenance électromécanique', type: 'CDI', lieu: 'Bargny', exp: 50, pub: 4, comp: ['Maintenance industrielle', 'Automatismes'], fil: ['meca', 'indus'],
  intro: 'Rejoignez l’équipe maintenance de la cimenterie de Bargny (fours, broyeurs, convoyeurs).', cands: [['a24', 'RECUE', 3], ['e15', 'RECUE', 2]] });
geree({ org: 'Direction régionale de l’hydraulique', titre: 'Ingénieur·e hydraulicien·ne', type: 'FONCTION_PUBLIQUE', lieu: 'Kédougou', exp: 33, pub: 14, comp: ['Hydraulique', 'SIG'], fil: ['civil'],
  intro: 'Poste de la fonction publique : suivi des forages et des adductions d’eau de la région.', cands: [['a25', 'PRESELECTIONNEE', 12]] });
geree({ org: 'Saloum Analytics', titre: 'Mission freelance — tableau de bord Power BI', type: 'FREELANCE', lieu: 'Télétravail', exp: 12, pub: 2, comp: ['Power BI', 'SQL'],
  intro: 'Mission de 20 jours pour une ONG : un tableau de bord de suivi de programmes.', cands: [['alumni', 'RECUE', 1]] });
geree({ org: 'AéroTech Ingénierie', titre: 'Ingénieur·e calcul de structures aéronautiques', type: 'CDI', lieu: 'Toulouse (France)', exp: 55, pub: 21, comp: ['Calcul de structures', 'Catia', 'Nastran'], fil: ['aero'],
  intro: 'Poste basé en France, visa pris en charge.', cands: [['a26', 'ENTRETIEN', 19], ['a27', 'NON_RETENUE', 18, { chemin: ['RECUE', 'NON_RETENUE'] }]] });
geree({ org: 'Sahel AgriTech', titre: 'Stage — Capteurs et irrigation connectée', type: 'STAGE', lieu: 'Richard-Toll', exp: 18, pub: 7, comp: ['Électronique embarquée', 'IoT'], fil: ['meca', 'info'],
  intro: 'Stage terrain de quatre mois sur nos parcelles pilotes.', cands: [['etudiant-tc2', 'PRESELECTIONNEE', 6], ['e16', 'RECUE', 3]] });
geree({ org: 'Atlantique Logistique Portuaire', titre: 'Ingénieur·e méthodes logistiques', type: 'CDI', lieu: 'Dakar, Port autonome', exp: 26, pub: 30, cloture: 2, comp: ['Lean', 'Supply chain'], fil: ['indus'],
  intro: 'Recrutement terminé : merci à tous les candidats.', cands: [['a28', 'RETENUE', 25], ['etudiant-dic2', 'NON_RETENUE', 24, { chemin: ['RECUE', 'NON_RETENUE'], cloture: true }]] });

// — Offres à vérifier par l'école (organismes non validés) : plus d'une page en modération —
const POSTES = [['Comptable junior', 'CDI', 'Dakar'], ['Technicien·ne réseaux', 'CDD', 'Thiès'], ['Stage — Développement web', 'STAGE', 'Dakar'],
  ['Professeur·e de mathématiques', 'CDD', 'Dakar, Parcelles Assainies'], ['Mécanicien·ne automobile', 'CDI', 'Pikine'], ['Commercial·e terrain', 'CDD', 'Kaolack'],
  ['Stage — Marketing digital', 'STAGE', 'Dakar'], ['Agent·e de saisie', 'CDD', 'Rufisque'], ['Développeur·se PHP', 'FREELANCE', 'Télétravail'],
  ['Électricien·ne bâtiment', 'CDD', 'Mbour'], ['Assistant·e de direction', 'CDI', 'Dakar'], ['Formateur·rice bureautique', 'FREELANCE', 'Thiès']];
for (let i = 0; i < 23; i += 1) {
  const [titre, type, lieu] = POSTES[i % POSTES.length];
  geree({ org: enAttente[i % enAttente.length], titre: i < POSTES.length ? titre : `${titre} (${i - POSTES.length + 2}e poste)`,
    type, lieu, exp: 20 + i, pub: null, creeIlYa: i * 0.4, statut: 'SOUMISE', intro: `Offre soumise par un organisme que l’école n’a pas encore validé. Poste : ${titre.toLowerCase()} à ${lieu}.`, cands: [] });
}
geree({ org: 'Cash Rapide Afrique', titre: 'Gagnez 500 000 F par semaine depuis chez vous', type: 'FREELANCE', lieu: 'Partout', exp: 10, statut: 'REFUSEE',
  motif: 'Offre sans poste réel, qui demande des frais d’inscription : refusée.', intro: 'Aucune compétence requise, versement de frais d’inscription.', cands: [] });

// — Offres relayées par les membres —
relayee({ auteur: 'alumni', entreprise: 'Orange Sénégal', source: 'LinkedIn', titre: 'Data scientist confirmé·e', type: 'CDI', lieu: 'Dakar', exp: 30, pub: 5, comp: ['Python', 'Machine learning'], fil: ['info'],
  intro: 'Vue sur LinkedIn : l’équipe data d’Orange recrute pour ses projets de scoring.' });
relayee({ auteur: 'alumni', entreprise: 'Senelec', source: 'Site de l’entreprise', titre: 'Ingénieur·e réseaux électriques', type: 'CDI', lieu: 'Dakar, Hann', exp: 21, pub: 11, fil: ['meca'],
  intro: 'Recrutement sur dossier, candidature sur le portail Senelec.', signalements: [['etudiant', 'LIEN_MORT', 'La page affiche une erreur 404.'], ['a30', 'LIEN_MORT', null]] });
relayee({ auteur: 'alumni', entreprise: 'Eiffage Sénégal', source: 'Emploi Dakar', titre: 'Conducteur·rice de travaux routiers', type: 'CDD', lieu: 'Tambacounda', exp: 25, pub: 40, statut: 'RETIREE', retireeIlYa: 3,
  intro: 'Retirée par son auteur : le poste est pourvu.' });
relayee({ auteur: 'alumni', entreprise: 'Air Sénégal', source: 'Facebook', titre: 'Technicien·ne maintenance avions', type: 'CDI', lieu: 'Diass', exp: -3, pub: 50, fil: ['aero'], intro: 'Offre expirée.' });
relayee({ auteur: 'etudiant', entreprise: 'Teranga Labs', source: 'Discord de la promo', titre: 'Stage — Développeur·se React', type: 'STAGE', lieu: 'Dakar', exp: 14, pub: 1, comp: ['React', 'TypeScript'], fil: ['info'],
  intro: 'Stage de trois mois, partagé sur le Discord de la promo.' });
relayee({ auteur: 'a31', entreprise: 'Banque du Littoral', source: 'LinkedIn', titre: 'Analyste risques de crédit', type: 'CDI', lieu: 'Dakar', exp: 19, pub: 8,
  intro: 'Poste à la direction des risques.', signalements: [['a32', 'ARNAQUE', 'Le lien redirige vers un site qui demande un paiement.'], ['e17', 'ARNAQUE', null], ['alumni', 'AUTRE', 'Le salaire annoncé paraît irréaliste.']] });
relayee({ auteur: 'a33', entreprise: 'Total Énergies Sénégal', source: 'Site de l’entreprise', titre: 'Ingénieur·e HSE', type: 'CDI', lieu: 'Dakar', exp: 40, pub: 13, fil: ['indus'],
  intro: 'Hygiène, sécurité, environnement sur les dépôts pétroliers.', signalements: [['e18', 'HORS_SUJET', 'Il s’agit d’une formation payante, pas d’un emploi.']] });
relayee({ auteur: 'p0', entreprise: 'Université Iba Der Thiam', source: 'Journal officiel', titre: 'Enseignant·e-chercheur·e en génie civil', type: 'FONCTION_PUBLIQUE', lieu: 'Thiès', exp: 45, pub: 16, fil: ['civil'],
  intro: 'Concours de recrutement d’enseignants-chercheurs.' });
relayee({ auteur: 'a34', entreprise: 'Sonatel', source: 'LinkedIn', titre: 'Ingénieur·e cybersécurité SOC', type: 'CDI', lieu: 'Dakar', exp: 9, pub: 22, comp: ['Cybersécurité', 'SIEM'], fil: ['info'],
  intro: 'Analyste au centre opérationnel de sécurité.', signalements: [['e19', 'LIEN_MORT', 'Lien expiré.', { classe: true }]] });
relayee({ auteur: 'a35', entreprise: 'Grands Moulins de Dakar', source: 'Emploi Dakar', titre: 'Responsable maintenance', type: 'CDI', lieu: 'Dakar', exp: 20, pub: 30, statut: 'RETIREE', retireeIlYa: 6,
  motif: 'Le lien d’origine mène à une offre de 2024 : retirée après signalements.', intro: 'Retirée par l’école.' });
relayee({ auteur: 'e20', entreprise: 'Expresso', source: 'Instagram', titre: 'Stage — Community manager', type: 'STAGE', lieu: 'Dakar', exp: 11, pub: 4, intro: 'Stage de deux mois.' });
relayee({ auteur: 'a36', entreprise: 'ONG Enda Énergie', source: 'ReliefWeb', titre: 'Chargé·e de projet énergies renouvelables', type: 'CDD', lieu: 'Ziguinchor', exp: 37, pub: 17, fil: ['meca', 'indus'],
  intro: 'Projet de mini-réseaux solaires en Casamance.' });
relayee({ auteur: 'a37', entreprise: 'Freelance Afrique', source: 'Malt', titre: 'Mission — Audit de sécurité d’une application', type: 'FREELANCE', lieu: 'Télétravail', exp: 6, pub: 2, comp: ['Cybersécurité'],
  intro: 'Mission de dix jours.' });

// ---------- Génération SQL ----------
const pdfs = [];
const filiereId = (f) => filieres[FIL[f]] ?? (() => { throw new Error(`filière ${f}`); })();
const competences = new Set();
for (const o of offres) for (const c of o.comp ?? []) competences.add(c);

sql('BEGIN;');
for (const c of competences) {
  sql(`INSERT INTO competences (id, cle, libelle) VALUES ('${uuid()}', ${txt(cleCompetence(c))}, ${txt(c)}) ON CONFLICT (cle) DO NOTHING;`);
}
for (const o of offres) {
  o.id = uuid();
  const statut = o.statut ?? 'PUBLIEE';
  const creeIlYa = o.creeIlYa ?? (o.pub ?? 1) + 0.2;
  const organisme = o.mode === 'GEREE' ? org(o.org) : null;
  const auteur = o.mode === 'GEREE' ? (o.auteurForce ?? organisme.auteur) : qui(o.auteur).id;
  const publiee = statut === 'SOUMISE' || (statut === 'REFUSEE' && o.mode === 'GEREE') ? 'NULL' : ilYa(o.pub ?? 0, 1);
  const modifiee = o.retireeIlYa !== undefined ? ilYa(o.retireeIlYa) : 'NULL';
  sql(`INSERT INTO offre_emploi (id, creee_le, date_expiration, description, lien_source, lieu, mode, modifiee_le, motif_decision, nom_entreprise, publiee_le,
    source, statut, titre, type_contrat, version, auteur_id, organisme_id, lettre_exigee, cloturee_le) VALUES ('${o.id}', ${ilYa(Math.floor(creeIlYa), Math.round((creeIlYa % 1) * 24) + 2)},
    ${dansJours(o.exp)}, ${txt(description(o))}, ${o.mode === 'RELAYEE' ? txt(`https://example.com/offres/${o.id.slice(-6)}`) : 'NULL'}, ${txt(o.lieu)}, '${o.mode}', ${modifiee},
    ${txt(o.motif)}, ${txt(o.entreprise)}, ${publiee}, ${txt(o.source)}, '${statut}', ${txt(o.titre)}, '${o.type}', 0, '${auteur}', ${organisme ? `'${organisme.id}'` : 'NULL'},
    ${o.lettre ? 'true' : 'false'}, ${o.cloture !== undefined ? ilYa(o.cloture) : 'NULL'});`);
  for (const c of o.comp ?? []) sql(`INSERT INTO offre_emploi_competence (offre_id, competence_id) SELECT '${o.id}', id FROM competences WHERE cle = ${txt(cleCompetence(c))};`);
  for (const f of o.fil ?? []) sql(`INSERT INTO offre_emploi_filiere (offre_id, filiere_id) VALUES ('${o.id}', '${filiereId(f)}');`);
  const questions = (o.questions ?? []).map((q, ordre) => ({ ...q, id: uuid(), ordre }));
  for (const q of questions) sql(`INSERT INTO question_offre_emploi (id, obligatoire, ordre, offre_id, intitule, type) VALUES ('${q.id}', ${q.obligatoire}, ${q.ordre}, '${o.id}', ${txt(q.intitule)}, '${q.type}');`);

  for (const [k, [membre, final, jours, options = {}]] of (o.cands ?? []).entries()) {
    const candidat = qui(membre);
    const id = uuid();
    const chemin = options.chemin ?? { RECUE: ['RECUE'], PRESELECTIONNEE: ['RECUE', 'PRESELECTIONNEE'], ENTRETIEN: ['RECUE', 'PRESELECTIONNEE', 'ENTRETIEN'],
      RETENUE: ['RECUE', 'PRESELECTIONNEE', 'ENTRETIEN', 'RETENUE'], NON_RETENUE: ['RECUE', 'NON_RETENUE'], RETIREE: ['RECUE', 'RETIREE'] }[final];
    const nomCv = `CV-${candidat.prenom}-${candidat.nom}.pdf`.normalize('NFD').replace(/[̀-ͯ]/g, '').replace(/\s+/g, '-');
    const pas = Math.max(0.3, jours / (chemin.length + 0.5));
    const instant = (i) => { const j = Math.max(0, jours - i * pas); return ilYa(Math.floor(j), Math.round((j % 1) * 24) + (k % 5)); };
    const lettre = o.lettre || options.lettre || k % 3 === 0 ? LETTRES[k % LETTRES.length] : null;
    const auteurDecision = options.parEcole ? admin : (o.mode === 'GEREE' ? (o.auteurForce ?? organisme.auteur) : null);
    sql(`INSERT INTO candidature_emploi (id, cv, envoyee_le, lettre_motivation, nom_cv, retiree_le, statut, version, candidat_id, offre_id, cv_supprime_le, note_privee)
      VALUES ('${id}', '${id}.pdf', ${instant(0)}, ${txt(lettre)}, ${txt(nomCv)}, ${final === 'RETIREE' ? instant(1) : 'NULL'}, '${final}', ${chemin.length - 1},
      '${candidat.id}', '${o.id}', ${options.cvEfface ? ilYa(Math.max(0, jours - 80)) : 'NULL'}, ${final === 'RECUE' || final === 'RETIREE' ? 'NULL' : txt(NOTES[k % NOTES.length])});`);
    chemin.forEach((s, i) => sql(`INSERT INTO historique_candidature_emploi (id, change_le, statut, auteur_id, candidature_id) VALUES ('${uuid()}', ${instant(i)}, '${s}',
      ${i === 0 || s === 'RETIREE' ? `'${candidat.id}'` : `'${auteurDecision}'`}, '${id}');`));
    for (const q of questions) {
      const valeur = q.type === 'OUI_NON' ? (k % 4 === 3 ? 'false' : 'true')
        : q.obligatoire ? 'Lors d’une panne de stockage un vendredi soir, j’ai basculé la base sur le réplica puis rejoué les journaux : 20 minutes d’interruption au lieu de plusieurs heures.'
        : (k % 2 ? 'Dès janvier' : null);
      if (valeur !== null) sql(`INSERT INTO reponse_candidature_emploi (id, candidature_id, question_id, valeur) VALUES ('${uuid()}', '${id}', '${q.id}', ${txt(valeur)});`);
    }
    if (!options.cvEfface) pdfs.push({ fichier: `${id}.pdf`, lignes: [`Curriculum vitae — ${candidat.prenom} ${candidat.nom}`, '', 'Données de démonstration EPT Alumni', `Candidature : ${o.titre}`] });
  }
  for (const [k, [membre, motif, commentaire, options = {}]] of (o.signalements ?? []).entries()) {
    sql(`INSERT INTO signalement_offre_emploi (id, cree_le, auteur_id, offre_id, commentaire, motif, traite_le, traite_par_id) VALUES ('${uuid()}', ${ilYa(Math.max(0, (o.pub ?? 1) - 1 - k))},
      '${qui(membre).id}', '${o.id}', ${txt(commentaire)}, '${motif}', ${options.classe ? ilYa(0, 5) : 'NULL'}, ${options.classe ? `'${admin}'` : 'NULL'});`);
  }
}
sql('COMMIT;');

// ---------- PDF ----------
function pdf(lignesTexte) {
  const echapper = (t) => t.replace(/\\/g, '\\\\').replace(/\(/g, '\\(').replace(/\)/g, '\\)');
  const flux = Buffer.from(`BT /F1 14 Tf 72 760 Td 20 TL ${lignesTexte.map((l) => `(${echapper(l)}) '`).join(' ')} ET`, 'latin1');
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
  morceaux.push(Buffer.from(`xref\n0 6\n0000000000 65535 f \n${positions.map((p) => `${String(p).padStart(10, '0')} 00000 n \n`).join('')}trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n${taille}\n%%EOF\n`));
  return Buffer.concat(morceaux);
}

// ---------- Écriture ----------
mkdirSync(SORTIE, { recursive: true });
writeFileSync(join(SORTIE, 'donnees.sql'), ['\\set ON_ERROR_STOP on', NETTOYAGE, ...lignes, ''].join('\n'));
rmSync(DOSSIER_CV, { recursive: true, force: true });
mkdirSync(DOSSIER_CV, { recursive: true });
for (const p of pdfs) writeFileSync(join(DOSSIER_CV, p.fichier), pdf(p.lignes));
const parStatut = offres.reduce((t, o) => ({ ...t, [`${o.mode} ${o.statut ?? 'PUBLIEE'}`]: (t[`${o.mode} ${o.statut ?? 'PUBLIEE'}`] ?? 0) + 1 }), {});
console.log(`    ${offres.length} offres (${Object.entries(parStatut).map(([k, n]) => `${k} : ${n}`).join(', ')}), ${pdfs.length} CV.`);
