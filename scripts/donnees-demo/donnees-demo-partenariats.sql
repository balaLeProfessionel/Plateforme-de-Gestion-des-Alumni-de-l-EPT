-- Module partenariats : conventions-cadres (tous les statuts, demandées par l'organisme ou saisies par l'école) et
-- accords de stage ou de mobilité (proposés, à venir, actifs, en préavis de résiliation, terminés, refusés, retirés),
-- avec leur historique et leurs pièces PDF (créées par charger.sh d'après les tables piece_*).
-- Dates calculées par rapport au jour du chargement. Identifiants stables (préfixe d3300000).
-- Pour modifier : éditer ce fichier puis relancer demo/demo.ps1 (ou charger.sh).
\set ON_ERROR_STOP on
begin;

create function pg_temp.u(cle text) returns uuid language sql as
  $$ select id from utilisateur where email = cle || '@demo.ept-alumni.invalid' $$;
create function pg_temp.org(n text) returns uuid language sql as $$ select id from organisme where nom = n $$;
create function pg_temp.fil(c text) returns uuid language sql as $$ select id from filiere where cle = c $$;
create function pg_temp.id(n int) returns uuid language sql as
  $$ select ('d3300000-0000-4000-8000-' || lpad(n::text, 12, '0'))::uuid $$;

-- ---------- Conventions-cadres ----------
insert into convention_partenariat (id, organisme_id, objet, domaines, message, origine, statut, date_signature, date_debut, date_fin,
  motif_decision, resiliation_demandee_le, resiliation_demandee_par, date_effet_resiliation, alerte_expiration_envoyee,
  cree_par_id, creee_le, modifiee_le, version) values
 (pg_temp.id(101), pg_temp.org('Saloum Analytics'), 'Convention-cadre de partenariat EPT – Saloum Analytics',
  'Stages, recrutement des diplômés, projets de fin d’études en science des données', null, 'ECOLE', 'ACTIVE',
  current_date - 600, current_date - 590, current_date + 1235, null, null, null, null, false,
  pg_temp.u('admin'), now() - interval '610 days', now() - interval '590 days', 2),
 (pg_temp.id(102), pg_temp.org('Teranga Télécom'), 'Convention-cadre de partenariat EPT – Teranga Télécom',
  'Stages, alternance, laboratoire 5G commun', null, 'ECOLE', 'ACTIVE',
  current_date - 1050, current_date - 1050, current_date + 45, null, null, null, null, true,
  pg_temp.u('admin'), now() - interval '1060 days', now() - interval '30 days', 3),
 (pg_temp.id(103), pg_temp.org('Institut d’études supérieures de Paris'), 'Accord-cadre de coopération académique',
  'Échanges d’étudiants, double diplôme, séjours d’enseignants', null, 'ECOLE', 'ACTIVE',
  current_date - 800, current_date - 790, current_date + 1035, null, null, null, null, false,
  pg_temp.u('admin'), now() - interval '820 days', now() - interval '790 days', 2),
 (pg_temp.id(104), pg_temp.org('Université du littoral Atlantique'), 'Convention de coopération scientifique',
  'Recherche en hydraulique côtière, mobilités d’enseignants', null, 'ORGANISME', 'ACTIVE',
  current_date - 400, current_date - 395, current_date + 700, null, current_date - 10, 'ORGANISME', current_date + 82, false,
  pg_temp.u('universite-atlantique'), now() - interval '430 days', now() - interval '10 days', 4),
 (pg_temp.id(105), pg_temp.org('Baobab Énergie'), 'Demande de partenariat — énergies renouvelables',
  'Stages, visites de sites, interventions en cours',
  'Nous accueillons déjà des stagiaires de l’EPT chaque année et souhaitons formaliser ce lien : visites de nos centrales, '
  || 'interventions dans le cours d’énergétique et un prix du meilleur projet solaire.',
  'ORGANISME', 'DEMANDEE', null, null, null, null, null, null, null, false,
  pg_temp.u('baobab-energie'), now() - interval '3 days', now() - interval '3 days', 0),
 (pg_temp.id(106), pg_temp.org('Jàmm Pay'), 'Demande de partenariat — paiement mobile',
  'Stages, hackathon annuel, mentorat des élèves de GIT', 'Notre équipe technique compte six diplômés de l’EPT : nous voulons ouvrir un parcours de stage dédié.',
  'ORGANISME', 'EN_EXAMEN', null, null, null, null, null, null, null, false,
  pg_temp.u('jamm-pay'), now() - interval '18 days', now() - interval '9 days', 1),
 (pg_temp.id(107), pg_temp.org('Sahel AgriTech'), 'Convention de partenariat — agriculture connectée',
  'Projets de fin d’études, capteurs et irrigation', 'Projet de convention envoyé au service juridique de l’école.',
  'ORGANISME', 'EN_NEGOCIATION', null, null, null, null, null, null, null, false,
  pg_temp.u('sahel-agritech'), now() - interval '45 days', now() - interval '12 days', 2),
 (pg_temp.id(108), pg_temp.org('Cap-Vert Construction'), 'Demande de partenariat — BTP',
  'Stages ouvriers', 'Partenariat pour accueillir les stages ouvriers de première année.',
  'ORGANISME', 'REFUSEE', null, null, null, 'Les stages ouvriers sont déjà couverts par la convention avec l’Agence des infrastructures ; nous vous recontacterons pour les stages ingénieurs.',
  null, null, null, false,
  pg_temp.u('cap-vert-construction'), now() - interval '120 days', now() - interval '100 days', 2),
 (pg_temp.id(109), pg_temp.org('Ciments de la Petite Côte'), 'Convention-cadre EPT – Ciments de la Petite Côte',
  'Stages, maintenance industrielle', null, 'ECOLE', 'EXPIREE',
  current_date - 1900, current_date - 1890, current_date - 65, null, null, null, null, true,
  pg_temp.u('admin'), now() - interval '1900 days', now() - interval '65 days', 3),
 (pg_temp.id(110), pg_temp.org('Atlantique Logistique Portuaire'), 'Convention-cadre EPT – Atlantique Logistique Portuaire',
  'Stages en logistique', null, 'ECOLE', 'RESILIEE',
  current_date - 900, current_date - 890, current_date + 200, null, current_date - 140, 'ECOLE', current_date - 50, false,
  pg_temp.u('admin'), now() - interval '900 days', now() - interval '50 days', 4),
 (pg_temp.id(111), pg_temp.org('Université du Québec à Trois-Rives'), 'Entente de coopération internationale',
  'Échanges en génie informatique, séjours de recherche', null, 'ECOLE', 'ACTIVE',
  current_date - 500, current_date - 500, current_date + 1325, null, null, null, null, false,
  pg_temp.u('admin'), now() - interval '505 days', now() - interval '500 days', 2)
on conflict (id) do nothing;

-- ---------- Accords de collaboration ----------
insert into accord_collaboration (id, organisme_id, convention_id, type, objet, description, nombre_places, propose_par, statut,
  date_debut, date_fin, motif_decision, resiliation_demandee_le, resiliation_demandee_par, date_effet_resiliation,
  cree_par_id, cree_le, modifie_le, version) values
 (pg_temp.id(201), pg_temp.org('Saloum Analytics'), pg_temp.id(101), 'STAGE', 'Stages de fin d’études en science des données',
  'Quatre places par an pour les DIC3 de GIT, encadrement par un ingénieur senior, gratification mensuelle.', 4, 'ECOLE', 'ACTIF',
  current_date - 300, current_date + 430, null, null, null, null, pg_temp.u('admin'), now() - interval '320 days', now() - interval '300 days', 2),
 (pg_temp.id(202), pg_temp.org('Institut d’études supérieures de Paris'), pg_temp.id(103), 'MOBILITE', 'Échanges et double diplôme en énergie',
  'Deux places de double diplôme et une place d’échange par an.', 3, 'ORGANISME', 'ACTIF',
  current_date - 420, current_date + 680, null, null, null, null, pg_temp.u('institut-paris'), now() - interval '450 days', now() - interval '420 days', 2),
 (pg_temp.id(203), pg_temp.org('Teranga Télécom'), pg_temp.id(102), 'STAGE', 'Alternance en réseaux et télécommunications',
  'Contrats d’alternance pour les DIC2 et DIC3, trois semaines en entreprise et une semaine à l’école.', 6, 'ORGANISME', 'A_VENIR',
  current_date + 35, current_date + 400, null, null, null, null, pg_temp.u('teranga-telecom'), now() - interval '20 days', now() - interval '8 days', 2),
 (pg_temp.id(204), pg_temp.org('Jàmm Pay'), null, 'STAGE', 'Stages d’été pour les élèves de DIC1 et DIC2',
  'Huit semaines en équipe produit, de juin à août.', 5, 'ORGANISME', 'PROPOSE',
  current_date + 190, current_date + 250, null, null, null, null, pg_temp.u('jamm-pay'), now() - interval '4 days', now() - interval '4 days', 0),
 (pg_temp.id(205), pg_temp.org('Université du littoral Atlantique'), pg_temp.id(104), 'MOBILITE', 'Séjours d’enseignants en hydraulique',
  'Deux séjours de quatre semaines par an.', 2, 'ECOLE', 'ACTIF',
  current_date - 380, current_date + 350, null, current_date - 10, 'ORGANISME', current_date + 82,
  pg_temp.u('admin'), now() - interval '400 days', now() - interval '10 days', 3),
 (pg_temp.id(206), pg_temp.org('Ciments de la Petite Côte'), pg_temp.id(109), 'STAGE', 'Stages de maintenance industrielle',
  null, 3, 'ECOLE', 'TERMINE',
  current_date - 1000, current_date - 70, null, null, null, null, pg_temp.u('admin'), now() - interval '1010 days', now() - interval '70 days', 3),
 (pg_temp.id(207), pg_temp.org('Cap-Vert Construction'), null, 'STAGE', 'Stages ouvriers sur chantier',
  null, 10, 'ORGANISME', 'REFUSE',
  current_date + 60, current_date + 120, 'Déjà couverts par un autre accord pour cette année.', null, null, null,
  pg_temp.u('cap-vert-construction'), now() - interval '95 days', now() - interval '90 days', 1),
 (pg_temp.id(208), pg_temp.org('Baobab Énergie'), null, 'STAGE', 'Stages de terrain sur centrales solaires',
  null, 2, 'ORGANISME', 'RETIRE',
  current_date + 30, current_date + 120, null, null, null, null, pg_temp.u('baobab-energie'), now() - interval '40 days', now() - interval '33 days', 1),
 (pg_temp.id(209), pg_temp.org('Université du Québec à Trois-Rives'), pg_temp.id(111), 'MOBILITE', 'Échanges en génie informatique',
  'Deux places par semestre dans chaque sens.', 2, 'ECOLE', 'ACTIF',
  current_date - 480, current_date + 1300, null, null, null, null, pg_temp.u('admin'), now() - interval '490 days', now() - interval '480 days', 2)
on conflict (id) do nothing;

insert into accord_collaboration_filiere (accord_id, filiere_id) values
 (pg_temp.id(201), pg_temp.fil('genie informatique et telecommunications')),
 (pg_temp.id(202), pg_temp.fil('genie electromecanique')),
 (pg_temp.id(203), pg_temp.fil('genie informatique et telecommunications')),
 (pg_temp.id(204), pg_temp.fil('genie informatique et telecommunications')),
 (pg_temp.id(205), pg_temp.fil('genie civil')),
 (pg_temp.id(206), pg_temp.fil('genie electromecanique')),
 (pg_temp.id(206), pg_temp.fil('genie industriel')),
 (pg_temp.id(207), pg_temp.fil('genie civil')),
 (pg_temp.id(209), pg_temp.fil('genie informatique et telecommunications'))
on conflict do nothing;

-- ---------- Pièces ----------
insert into piece_convention_partenariat (id, convention_id, nom_fichier, nom_stocke, taille, deposee_par_organisme, ajoutee_par_id, ajoutee_le) values
 (pg_temp.id(301), pg_temp.id(101), 'Convention signée Saloum Analytics.pdf', pg_temp.id(301) || '.pdf', 640, false, pg_temp.u('admin'), now() - interval '590 days'),
 (pg_temp.id(302), pg_temp.id(102), 'Convention signée Teranga Télécom.pdf', pg_temp.id(302) || '.pdf', 640, false, pg_temp.u('admin'), now() - interval '1050 days'),
 (pg_temp.id(303), pg_temp.id(103), 'Accord-cadre signé.pdf', pg_temp.id(303) || '.pdf', 640, false, pg_temp.u('admin'), now() - interval '790 days'),
 (pg_temp.id(304), pg_temp.id(105), 'Présentation Baobab Énergie.pdf', pg_temp.id(304) || '.pdf', 640, true, pg_temp.u('baobab-energie'), now() - interval '3 days'),
 (pg_temp.id(305), pg_temp.id(107), 'Projet de convention v2.pdf', pg_temp.id(305) || '.pdf', 640, true, pg_temp.u('sahel-agritech'), now() - interval '12 days')
on conflict (id) do nothing;
insert into piece_accord (id, accord_id, nom_fichier, nom_stocke, taille, deposee_par_organisme, ajoutee_par_id, ajoutee_le) values
 (pg_temp.id(401), pg_temp.id(201), 'Annexe stages 2026.pdf', pg_temp.id(401) || '.pdf', 640, false, pg_temp.u('admin'), now() - interval '300 days'),
 (pg_temp.id(402), pg_temp.id(203), 'Calendrier de l’alternance.pdf', pg_temp.id(402) || '.pdf', 640, true, pg_temp.u('teranga-telecom'), now() - interval '20 days'),
 (pg_temp.id(403), pg_temp.id(204), 'Fiche de poste stage d’été.pdf', pg_temp.id(403) || '.pdf', 640, true, pg_temp.u('jamm-pay'), now() - interval '4 days')
on conflict (id) do nothing;

-- ---------- Historique ----------
insert into historique_convention (id, convention_id, action, auteur_id, date_action, details, motif)
select pg_temp.id(1000 + row_number() over (order by v.quand desc)::int), v.convention, v.action, v.auteur, now() - v.quand, v.details, v.motif
from (values
  (pg_temp.id(101), 'SAISIE', pg_temp.u('admin'), interval '610 days', null, null),
  (pg_temp.id(101), 'ACTIVATION', pg_temp.u('admin'), interval '590 days', null, null),
  (pg_temp.id(101), 'AJOUT_PIECE', pg_temp.u('admin'), interval '590 days', 'Convention signée Saloum Analytics.pdf', null),
  (pg_temp.id(102), 'SAISIE', pg_temp.u('admin'), interval '1060 days', null, null),
  (pg_temp.id(102), 'ACTIVATION', pg_temp.u('admin'), interval '1050 days', null, null),
  (pg_temp.id(103), 'SAISIE', pg_temp.u('admin'), interval '820 days', null, null),
  (pg_temp.id(103), 'ACTIVATION', pg_temp.u('admin'), interval '790 days', null, null),
  (pg_temp.id(104), 'DEMANDE', pg_temp.u('universite-atlantique'), interval '430 days', null, null),
  (pg_temp.id(104), 'EXAMEN', pg_temp.u('admin'), interval '420 days', null, null),
  (pg_temp.id(104), 'ACTIVATION', pg_temp.u('admin'), interval '395 days', null, null),
  (pg_temp.id(104), 'RESILIATION', pg_temp.u('universite-atlantique'), interval '10 days', 'Prend effet dans trois mois', 'Réorganisation de nos partenariats internationaux.'),
  (pg_temp.id(105), 'DEMANDE', pg_temp.u('baobab-energie'), interval '3 days', null, null),
  (pg_temp.id(105), 'AJOUT_PIECE', pg_temp.u('baobab-energie'), interval '3 days', 'Présentation Baobab Énergie.pdf', null),
  (pg_temp.id(106), 'DEMANDE', pg_temp.u('jamm-pay'), interval '18 days', null, null),
  (pg_temp.id(106), 'EXAMEN', pg_temp.u('admin'), interval '9 days', null, null),
  (pg_temp.id(107), 'DEMANDE', pg_temp.u('sahel-agritech'), interval '45 days', null, null),
  (pg_temp.id(107), 'EXAMEN', pg_temp.u('admin'), interval '35 days', null, null),
  (pg_temp.id(107), 'NEGOCIATION', pg_temp.u('admin'), interval '20 days', null, null),
  (pg_temp.id(107), 'AJOUT_PIECE', pg_temp.u('sahel-agritech'), interval '12 days', 'Projet de convention v2.pdf', null),
  (pg_temp.id(108), 'DEMANDE', pg_temp.u('cap-vert-construction'), interval '120 days', null, null),
  (pg_temp.id(108), 'REFUS', pg_temp.u('admin'), interval '100 days', null, 'Les stages ouvriers sont déjà couverts par la convention avec l’Agence des infrastructures.'),
  (pg_temp.id(109), 'SAISIE', pg_temp.u('admin'), interval '1900 days', null, null),
  (pg_temp.id(109), 'EXPIRATION', null, interval '65 days', null, null),
  (pg_temp.id(110), 'SAISIE', pg_temp.u('admin'), interval '900 days', null, null),
  (pg_temp.id(110), 'RESILIATION', pg_temp.u('admin'), interval '140 days', null, 'Plus aucun stagiaire accueilli depuis deux ans.'),
  (pg_temp.id(110), 'RESILIATION_EFFECTIVE', null, interval '50 days', null, null),
  (pg_temp.id(111), 'SAISIE', pg_temp.u('admin'), interval '505 days', null, null),
  (pg_temp.id(111), 'ACTIVATION', pg_temp.u('admin'), interval '500 days', null, null)
) v(convention, action, auteur, quand, details, motif)
on conflict (id) do nothing;

insert into historique_accord (id, accord_id, action, auteur_id, date_action, details, motif)
select pg_temp.id(2000 + row_number() over (order by v.quand desc)::int), v.accord, v.action, v.auteur, now() - v.quand, v.details, v.motif
from (values
  (pg_temp.id(201), 'PROPOSITION', pg_temp.u('admin'), interval '320 days', null, null),
  (pg_temp.id(201), 'ACCEPTATION', pg_temp.u('kerdata'), interval '310 days', null, null),
  (pg_temp.id(201), 'DEBUT', null, interval '300 days', null, null),
  (pg_temp.id(202), 'PROPOSITION', pg_temp.u('institut-paris'), interval '450 days', null, null),
  (pg_temp.id(202), 'ACCEPTATION', pg_temp.u('admin'), interval '430 days', null, null),
  (pg_temp.id(202), 'DEBUT', null, interval '420 days', null, null),
  (pg_temp.id(203), 'PROPOSITION', pg_temp.u('teranga-telecom'), interval '20 days', null, null),
  (pg_temp.id(203), 'ACCEPTATION', pg_temp.u('admin'), interval '8 days', null, null),
  (pg_temp.id(204), 'PROPOSITION', pg_temp.u('jamm-pay'), interval '4 days', null, null),
  (pg_temp.id(205), 'PROPOSITION', pg_temp.u('admin'), interval '400 days', null, null),
  (pg_temp.id(205), 'ACCEPTATION', pg_temp.u('universite-atlantique'), interval '390 days', null, null),
  (pg_temp.id(205), 'DEBUT', null, interval '380 days', null, null),
  (pg_temp.id(205), 'RESILIATION', pg_temp.u('universite-atlantique'), interval '10 days', 'Prend effet dans trois mois', 'Réorganisation de nos partenariats internationaux.'),
  (pg_temp.id(206), 'PROPOSITION', pg_temp.u('admin'), interval '1010 days', null, null),
  (pg_temp.id(206), 'FIN', null, interval '70 days', null, null),
  (pg_temp.id(207), 'PROPOSITION', pg_temp.u('cap-vert-construction'), interval '95 days', null, null),
  (pg_temp.id(207), 'REFUS', pg_temp.u('admin'), interval '90 days', null, 'Déjà couverts par un autre accord pour cette année.'),
  (pg_temp.id(208), 'PROPOSITION', pg_temp.u('baobab-energie'), interval '40 days', null, null),
  (pg_temp.id(208), 'RETRAIT', pg_temp.u('baobab-energie'), interval '33 days', null, 'Nos sites ne peuvent pas accueillir de stagiaires cette saison.'),
  (pg_temp.id(209), 'PROPOSITION', pg_temp.u('admin'), interval '490 days', null, null),
  (pg_temp.id(209), 'DEBUT', null, interval '480 days', null, null)
) v(accord, action, auteur, quand, details, motif)
on conflict (id) do nothing;

commit;
