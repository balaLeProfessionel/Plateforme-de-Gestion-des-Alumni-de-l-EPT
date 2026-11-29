-- Variété des statuts : complète les modules pour que chaque statut possible apparaisse au moins une fois, avec un
-- parcours plausible.
--  1. Stages : offres dans tous les états (dont refusées et retirée), candidatures avec avis, stages en préparation,
--     confirmés, annulés, déclarés, refusés ; conventions, évaluations et rapports à chaque étape ; sollicitations ;
--     un chef de département par filière.
--  2. Mentorat : programmes en brouillon, en cours et clos, mentorats de programme avec étapes atteintes, séances
--     annulées.
--  3. Divers : événements annulés, articles en brouillon et supprimé, comptes suspendus, accord résilié, convention
--     annulée, candidature de mobilité annulée.
-- Identifiants stables préfixés d3600000. Dates relatives au jour du chargement. Rejouable.
\set ON_ERROR_STOP on
begin;

create function pg_temp.p(prenom text, nom text) returns uuid language sql as
  $$ select id from utilisateur where utilisateur.prenom = p.prenom and utilisateur.nom = p.nom order by date_creation limit 1 $$;
create function pg_temp.org(n text) returns uuid language sql as $$ select id from organisme where nom = n $$;
-- Compte d'un organisme (le premier créé).
create function pg_temp.compte(n text) returns uuid language sql as
  $$ select u.id from utilisateur u join organisme o on o.id = u.organisme_id where o.nom = n order by u.date_creation limit 1 $$;
create function pg_temp.fil(c text) returns uuid language sql as $$ select id from filiere where cle = c $$;
create function pg_temp.dom(l text) returns uuid language sql as $$ select id from domaines_mentorat where libelle = l $$;
create function pg_temp.id(n bigint) returns uuid language sql as
  $$ select ('d3600000-0000-4000-8000-' || lpad(n::text, 12, '0'))::uuid $$;
-- Date de l'année en cours (mois, jour), décalée de d années.
create function pg_temp.j(m int, d int, an int default 0) returns date language sql as
  $$ select make_date(extract(year from current_date)::int + an, m, d) $$;
create function pg_temp.admin() returns uuid language sql as $$ select 'f7de9858-2346-53fe-a544-d2cc267a6f17'::uuid $$;

-- ============================================================================================================
-- 1. STAGES
-- ============================================================================================================

-- Un chef de département pour chaque filière (le Génie Électromécanique en a déjà un).
update utilisateur set filiere_id = pg_temp.fil('genie civil') where id = pg_temp.p('Saliou', 'Ka') and filiere_id is null;
update utilisateur set filiere_id = pg_temp.fil('genie industriel') where id = pg_temp.p('Rokhaya', 'Gaye') and filiere_id is null;
update utilisateur set filiere_id = pg_temp.fil('genie aeronautique et aerospatial') where id = pg_temp.p('Fatou Binetou', 'Ndiaye') and filiere_id is null;
insert into chef_departement (filiere_id, chef_id, designe_le, designe_par_id)
select pg_temp.fil(f), pg_temp.p(pr, n), now() - make_interval(days => j), pg_temp.admin()
from (values ('genie informatique et telecommunications', 'Pierre', 'Mendy', 400), ('genie civil', 'Saliou', 'Ka', 730),
             ('genie industriel', 'Rokhaya', 'Gaye', 210), ('genie aeronautique et aerospatial', 'Fatou Binetou', 'Ndiaye', 95)) v(f, pr, n, j)
where pg_temp.p(pr, n) is not null
on conflict do nothing;

-- Offres de stage dans tous les états.
insert into offre_stage (id, organisme_id, titre, description, competences, duree_mois, type_stage, lieu, date_debut_prevue,
  nombre_places, date_limite_candidature, statut, motif_decision, creee_par_id, creee_le, publiee_le, liste_publiee_le, version)
values
 (pg_temp.id(1), pg_temp.org('Dakar Cloud Services'), 'Migration d’une plateforme de facturation vers Kubernetes',
  'Conteneuriser les services de facturation, mettre en place le déploiement continu et la supervision (Prometheus, Grafana), puis piloter la bascule en production.',
  'Linux, Docker, notions de Kubernetes, scripts', 6, 'PFE', 'Dakar, Plateau', date_trunc('month', current_date + interval '3 months')::date,
  2, current_date + 25, 'PUBLIEE', null, pg_temp.compte('Dakar Cloud Services'), now() - interval '9 days', now() - interval '8 days', null, 0),
 (pg_temp.id(2), pg_temp.org('Ciments de la Petite Côte'), 'Optimisation énergétique du broyeur à ciment',
  'Mesurer les consommations du broyeur, identifier les pertes et proposer un plan d’économie d’énergie chiffré.',
  'Électrotechnique, mesures, tableur', 3, 'MAITRISE', 'Rufisque', pg_temp.j(6, 15, 1),
  2, current_date + 15, 'PUBLIEE', null, pg_temp.compte('Ciments de la Petite Côte'), now() - interval '20 days', now() - interval '18 days', null, 0),
 (pg_temp.id(3), pg_temp.org('AéroTech Ingénierie'), 'Analyse vibratoire d’un banc d’essai moteur',
  'Instrumenter un banc d’essai, traiter les signaux vibratoires et établir des seuils d’alerte pour la maintenance conditionnelle.',
  'Traitement du signal, Python ou MATLAB, mécanique vibratoire', 6, 'PFE', 'Dakar, Yoff', date_trunc('month', current_date + interval '1 month')::date,
  3, current_date - 30, 'LISTE_PUBLIEE', null, pg_temp.compte('AéroTech Ingénierie'), now() - interval '75 days', now() - interval '72 days', now() - interval '12 days', 0),
 (pg_temp.id(4), pg_temp.org('Atlantique Aéro Maintenance'), 'Stage ouvrier en atelier de maintenance aéronautique',
  'Participer aux visites d’entretien sous la conduite des techniciens : démontage, contrôles, traçabilité des interventions.',
  'Rigueur, respect des procédures, sens du travail en équipe', 2, 'OUVRIER', 'Dakar, aéroport Blaise-Diagne', pg_temp.j(7, 1, 1),
  4, current_date - 3, 'PUBLIEE', null, pg_temp.compte('Atlantique Aéro Maintenance'), now() - interval '45 days', now() - interval '44 days', null, 0),
 (pg_temp.id(5), pg_temp.org('Mines du Sénégal oriental'), 'Plan de maintenance préventive des engins miniers',
  'Analyser l’historique des pannes de la flotte de tombereaux et construire un plan de maintenance préventive.',
  'Maintenance industrielle, fiabilité, tableur', 3, 'MAITRISE', 'Kédougou', pg_temp.j(6, 22, 1),
  2, current_date + 45, 'SOUMISE', null, pg_temp.compte('Mines du Sénégal oriental'), now() - interval '1 day', null, null, 0),
 (pg_temp.id(6), pg_temp.org('Génie Nord Consultants'), 'Étude géotechnique d’un échangeur routier',
  'Reprendre les sondages existants et dimensionner les fondations d’un échangeur sur la route de Saint-Louis.',
  'Mécanique des sols, géotechnique', 6, 'PFE', 'Saint-Louis', date_trunc('month', current_date + interval '3 months')::date,
  1, current_date + 30, 'REFUSEE',
  'Le sujet décrit une mission de production sans part d’étude ni encadrant désigné. Précisez le rôle du tuteur et la partie de conception confiée au stagiaire, puis soumettez une nouvelle offre.',
  pg_temp.compte('Génie Nord Consultants'), now() - interval '16 days', null, null, 0),
 (pg_temp.id(7), pg_temp.org('Sahel Énergie Distribution'), 'Alternance — supervision SCADA du réseau électrique',
  'Développer les écrans de supervision du réseau moyenne tension et automatiser les rapports d’incidents.',
  'Python, bases de données, réseaux industriels', 12, 'ALTERNANCE', 'Thiès', date_trunc('month', current_date + interval '2 months')::date,
  1, current_date + 20, 'REFUSEE',
  'Le rythme demandé (quatre semaines en entreprise pour une à l’école) n’est pas compatible avec le calendrier de l’alternance de l’EPT. Merci de reprendre l’offre avec le rythme de l’école.',
  pg_temp.compte('Sahel Énergie Distribution'), now() - interval '26 days', null, null, 0),
 (pg_temp.id(8), pg_temp.org('Atlantique Logistique Portuaire'), 'Simulation des flux de conteneurs au terminal',
  'Modéliser les flux de conteneurs du terminal et tester des scénarios d’organisation des grues.',
  'Recherche opérationnelle, simulation, Python', 3, 'MAITRISE', 'Dakar, port autonome', pg_temp.j(6, 15, 1),
  1, current_date + 10, 'RETIREE', 'Poste pourvu en interne : l’offre est retirée par l’organisme.',
  pg_temp.compte('Atlantique Logistique Portuaire'), now() - interval '35 days', now() - interval '33 days', null, 0),
 (pg_temp.id(9), pg_temp.org('Teranga Télécom'), 'Supervision du réseau de fibre optique',
  'Cartographier le réseau de fibre optique de la région de Thiès et outiller le suivi des incidents.',
  'Réseaux, SIG, scripts', 3, 'MAITRISE', 'Thiès', pg_temp.j(6, 16),
  3, pg_temp.j(4, 12), 'LISTE_PUBLIEE', null, pg_temp.compte('Teranga Télécom'),
  pg_temp.j(3, 2)::timestamp, pg_temp.j(3, 4)::timestamp, pg_temp.j(5, 3)::timestamp, 0),
 (pg_temp.id(10), pg_temp.org('Thiès Ingénierie Conseil'), 'Stage d’inclusion — découverte d’un bureau d’études',
  'Découvrir les métiers d’un bureau d’études pluridisciplinaire : réunions de chantier, métrés, rédaction de rapports.',
  'Curiosité, aisance relationnelle', 1, 'INCLUSION', 'Thiès', pg_temp.j(7, 15, 1),
  3, current_date + 10, 'PUBLIEE', null, pg_temp.compte('Thiès Ingénierie Conseil'), now() - interval '4 days', now() - interval '3 days', null, 0)
on conflict do nothing;

-- Candidatures (CV en PDF générés par charger.sh). Avis de l'organisme : en attente, retenue, non retenue.
insert into candidature (id, offre_id, etudiant_id, cv, nom_cv, lettre_motivation, statut, avis_organisme, avis_donne_le, envoyee_le, retiree_le, version)
select pg_temp.id(100 + n), pg_temp.id(o), pg_temp.p(pr, nm), pg_temp.id(100 + n) || '.pdf', 'CV ' || pr || ' ' || nm || '.pdf', lettre,
  statut, avis, case when avis <> 'EN_ATTENTE' then envoi + interval '6 days' end, envoi,
  case when statut = 'RETIREE' then envoi + interval '3 days' end, 0
from (values
  -- Kubernetes (PFE, ouverte)
  (1, 1, 'Bineta', 'Camara', 'J’ai déployé notre projet de semestre sur un cluster k3s ; je souhaite en faire mon métier.', 'ENVOYEE', 'EN_ATTENTE', now() - interval '6 days'),
  (2, 1, 'Omar', 'Badji', null, 'ENVOYEE', 'EN_ATTENTE', now() - interval '4 days'),
  (3, 1, 'Mor', 'Dia', 'Mon mémoire de Master porte sur l’orchestration de conteneurs.', 'ENVOYEE', 'RETENUE', now() - interval '7 days'),
  (4, 1, 'Yacine', 'Diouf', null, 'ENVOYEE', 'NON_RETENUE', now() - interval '8 days'),
  -- Broyeur à ciment (maîtrise, ouverte)
  (5, 2, 'Coumba', 'Sarr', 'Électromécanicienne, je m’intéresse à l’efficacité énergétique industrielle.', 'ENVOYEE', 'EN_ATTENTE', now() - interval '10 days'),
  (6, 2, 'Modou', 'Wade', null, 'ENVOYEE', 'RETENUE', now() - interval '15 days'),
  (7, 2, 'Aliou', 'Barry', null, 'ENVOYEE', 'NON_RETENUE', now() - interval '14 days'),
  (8, 2, 'Aïda', 'Sène', 'Je prépare mon départ en double diplôme et souhaite une première expérience en industrie lourde.', 'ENVOYEE', 'EN_ATTENTE', now() - interval '2 days'),
  (9, 2, 'Elhadji', 'Barry', null, 'RETIREE', 'EN_ATTENTE', now() - interval '12 days'),
  -- Banc moteur (PFE, liste publiée)
  (10, 3, 'Mor', 'Tall', null, 'ENVOYEE', 'RETENUE', now() - interval '50 days'),
  (11, 3, 'Khadim', 'Sall', null, 'ENVOYEE', 'RETENUE', now() - interval '48 days'),
  (12, 3, 'Kiné', 'Sarr', null, 'ENVOYEE', 'RETENUE', now() - interval '46 days'),
  (13, 3, 'Ibrahima', 'Cissé', null, 'ENVOYEE', 'NON_RETENUE', now() - interval '45 days'),
  -- Atelier aéronautique (ouvrier, candidatures closes, liste en préparation)
  (14, 4, 'Ibrahima', 'Coly', null, 'ENVOYEE', 'RETENUE', now() - interval '30 days'),
  (15, 4, 'Aïssatou', 'Seck', null, 'ENVOYEE', 'RETENUE', now() - interval '28 days'),
  (16, 4, 'Dieynaba', 'Kébé', null, 'ENVOYEE', 'EN_ATTENTE', now() - interval '20 days'),
  (17, 4, 'Djibril', 'Barry', null, 'ENVOYEE', 'NON_RETENUE', now() - interval '25 days'),
  (18, 4, 'Massamba', 'Cissé', null, 'ENVOYEE', 'EN_ATTENTE', now() - interval '9 days'),
  (19, 4, 'Malick', 'Tall', null, 'RETIREE', 'EN_ATTENTE', now() - interval '18 days'),
  -- Fibre optique (maîtrise de l'été dernier, terminée)
  (20, 9, 'Bineta', 'Camara', null, 'ENVOYEE', 'RETENUE', pg_temp.j(3, 20)::timestamptz),
  (21, 9, 'Omar', 'Badji', null, 'ENVOYEE', 'RETENUE', pg_temp.j(3, 21)::timestamptz),
  (22, 9, 'Ibrahima', 'Badji', null, 'ENVOYEE', 'RETENUE', pg_temp.j(3, 25)::timestamptz),
  (23, 9, 'Kiné', 'Sarr', null, 'ENVOYEE', 'NON_RETENUE', pg_temp.j(3, 27)::timestamptz),
  -- Inclusion (ouverte à tous)
  (24, 10, 'Yacine', 'Ndiaye', 'Je suis en première année et je veux découvrir le métier d’ingénieur conseil.', 'ENVOYEE', 'EN_ATTENTE', now() - interval '2 days'),
  (25, 10, 'Penda', 'Dramé', null, 'ENVOYEE', 'EN_ATTENTE', now() - interval '1 day')
) v(n, o, pr, nm, lettre, statut, avis, envoi)
where pg_temp.p(pr, nm) is not null
on conflict do nothing;

-- Stages : liste en préparation, confirmés (à venir, terminés), annulé après publication, déclarés (en attente,
-- validé, refusés).
insert into stage (id, etudiant_id, organisme_id, organisme_propose, offre_id, candidature_id, type_stage, sujet, lieu, date_debut, date_fin,
  statut, encadrant_interne_id, tuteur_nom, tuteur_fonction, tuteur_email, tuteur_telephone, motif, cree_par_id, cree_le, confirme_le,
  annule_le, decide_par_id, decide_le, version)
select pg_temp.id(200 + n), pg_temp.p(pr, nm), case when org is not null then pg_temp.org(org) end, propose,
  case when o is not null then pg_temp.id(o) end, case when c is not null then pg_temp.id(100 + c) end,
  type_stage, sujet, lieu, debut, fin, statut, case when enc_pr is not null then pg_temp.p(enc_pr, enc_nm) end,
  tuteur, fonction, courriel, tel, motif, coalesce(par, pg_temp.admin()), cree, confirme, annule,
  case when statut in ('REFUSE') or (statut = 'CONFIRME' and o is null) then pg_temp.admin() end,
  case when statut in ('REFUSE') or (statut = 'CONFIRME' and o is null) then cree + interval '3 days' end, 0
from (values
  -- Liste définitive de l'atelier aéronautique en préparation (invisible pour l'organisme et les étudiants).
  (1, 'Ibrahima', 'Coly', 'Atlantique Aéro Maintenance', null::text, 4, 14, 'OUVRIER', 'Stage ouvrier en atelier de maintenance aéronautique', 'Dakar, aéroport Blaise-Diagne',
   pg_temp.j(7, 1, 1), pg_temp.j(8, 31, 1), 'EN_PREPARATION', null::text, null::text, null::text, null::text, null::text, null::text, null::text, null::text,
   now() - interval '1 day', null::timestamptz, null::timestamptz),
  (2, 'Aïssatou', 'Seck', 'Atlantique Aéro Maintenance', null, 4, 15, 'OUVRIER', 'Stage ouvrier en atelier de maintenance aéronautique', 'Dakar, aéroport Blaise-Diagne',
   pg_temp.j(7, 1, 1), pg_temp.j(8, 31, 1), 'EN_PREPARATION', null, null, null, null, null, null, null, null, now() - interval '1 day', null, null),
  -- PFE sur banc moteur : liste publiée, deux confirmés, un annulé (désistement).
  (3, 'Mor', 'Tall', 'AéroTech Ingénierie', null, 3, 10, 'PFE', 'Analyse vibratoire d’un banc d’essai moteur', 'Dakar, Yoff',
   date_trunc('month', current_date + interval '1 month')::date, (date_trunc('month', current_date + interval '7 months') - interval '1 day')::date,
   'CONFIRME', 'Abdoulaye', 'Sow', 'Mamadou Ndao', 'Responsable essais', 'mamadou.ndao@aerotech-ingenierie.sn', '+221 77 412 36 90', null, null,
   now() - interval '14 days', now() - interval '12 days', null),
  (4, 'Khadim', 'Sall', 'AéroTech Ingénierie', null, 3, 11, 'PFE', 'Analyse vibratoire d’un banc d’essai moteur', 'Dakar, Yoff',
   date_trunc('month', current_date + interval '1 month')::date, (date_trunc('month', current_date + interval '7 months') - interval '1 day')::date,
   'CONFIRME', 'Abdoulaye', 'Sow', 'Mamadou Ndao', 'Responsable essais', 'mamadou.ndao@aerotech-ingenierie.sn', '+221 77 412 36 90', null, null,
   now() - interval '14 days', now() - interval '12 days', null),
  (5, 'Kiné', 'Sarr', 'AéroTech Ingénierie', null, 3, 12, 'PFE', 'Analyse vibratoire d’un banc d’essai moteur', 'Dakar, Yoff',
   date_trunc('month', current_date + interval '1 month')::date, (date_trunc('month', current_date + interval '7 months') - interval '1 day')::date,
   'ANNULE', null, null, null, null, null, null,
   'L’étudiante a obtenu un PFE dans son domaine (génie industriel) : retirée de la liste à sa demande, avec l’accord de l’organisme.', null,
   now() - interval '14 days', now() - interval '12 days', now() - interval '5 days'),
  -- Maîtrise de l'été dernier chez Teranga Télécom : terminée.
  (6, 'Bineta', 'Camara', 'Teranga Télécom', null, 9, 20, 'MAITRISE', 'Supervision du réseau de fibre optique', 'Thiès',
   pg_temp.j(6, 16), pg_temp.j(8, 29), 'CONFIRME', 'Pierre', 'Mendy', 'Khady Diouf', 'Ingénieure réseau', 'khady.diouf@terangatelecom.sn', '+221 76 228 14 05', null, null,
   pg_temp.j(5, 1)::timestamptz, pg_temp.j(5, 3)::timestamptz, null),
  (7, 'Omar', 'Badji', 'Teranga Télécom', null, 9, 21, 'MAITRISE', 'Supervision du réseau de fibre optique', 'Thiès',
   pg_temp.j(6, 16), pg_temp.j(8, 29), 'CONFIRME', 'Pierre', 'Mendy', 'Khady Diouf', 'Ingénieure réseau', 'khady.diouf@terangatelecom.sn', null, null, null,
   pg_temp.j(5, 1)::timestamptz, pg_temp.j(5, 3)::timestamptz, null),
  (8, 'Ibrahima', 'Badji', 'Teranga Télécom', null, 9, 22, 'MAITRISE', 'Supervision du réseau de fibre optique', 'Thiès',
   pg_temp.j(6, 16), pg_temp.j(8, 29), 'CONFIRME', 'Saliou', 'Ka', 'Khady Diouf', 'Ingénieure réseau', 'khady.diouf@terangatelecom.sn', null, null, null,
   pg_temp.j(5, 1)::timestamptz, pg_temp.j(5, 3)::timestamptz, null),
  -- Déclarations hors offre.
  (9, 'Samba', 'Bodian', 'Dakar Cloud Services', null, null, null, 'ALTERNANCE', 'Alternance — exploitation d’une plateforme cloud', 'Dakar, Plateau',
   date_trunc('month', current_date + interval '1 month')::date, (date_trunc('month', current_date + interval '13 months') - interval '1 day')::date,
   'DECLARE', null, null, 'Ousseynou Gning', 'Responsable infrastructure', 'ousseynou.gning@dakarcloud.sn', '+221 78 145 77 31', null, 'self',
   now() - interval '2 days', null, null),
  (10, 'Aminata', 'Thiam', null, 'Laboratoire d’informatique de l’université Cheikh Anta Diop', null, null, 'RECHERCHE', 'Apprentissage fédéré pour les données de santé', 'Dakar, Fann',
   date_trunc('month', current_date + interval '2 months')::date, (date_trunc('month', current_date + interval '5 months') - interval '1 day')::date,
   'DECLARE', null, null, 'Pr Mamadou Lamine Ba', 'Directeur du laboratoire', 'mamadoulamine.ba@ucad.edu.sn', null, null, 'self',
   now() - interval '5 days', null, null),
  (11, 'Mame Diarra', 'Dieng', 'Saloum Analytics', null, null, null, 'MAITRISE', 'Tableau de bord de suivi des ventes pour une chaîne de distribution', 'Dakar, Mermoz',
   pg_temp.j(6, 15, 1), pg_temp.j(8, 31, 1), 'CONFIRME', 'Pierre', 'Mendy', 'Awa Ndiaye', 'Responsable produit', 'awa.ndiaye@saloumanalytics.sn', null, null, 'self',
   now() - interval '20 days', now() - interval '17 days', null),
  (12, 'Penda', 'Sall', null, 'Air Sénégal — atelier pièces de rechange', null, null, 'MAITRISE', 'Gestion des stocks de pièces de rechange', 'Dakar',
   pg_temp.j(6, 15, 1), pg_temp.j(8, 31, 1), 'REFUSE', null, null, 'Moustapha Diallo', 'Chef d’atelier', 'moustapha.diallo@gmail.com', null,
   'Le tuteur proposé n’est pas ingénieur et le sujet relève de la gestion de stock, pas de l’aéronautique. Déclarez un autre stage ou candidatez aux offres de la filière.',
   'self', now() - interval '25 days', null, null),
  (13, 'Djibril', 'Niang', null, 'Entreprise Ndiaye Bâtiment', null, null, 'MAITRISE', 'Suivi de chantier d’un immeuble R+4', 'Mbour',
   pg_temp.j(5, 4, 1), pg_temp.j(7, 15, 1), 'REFUSE', null, null, 'Abdou Ndiaye', 'Gérant', 'ndiayebatiment@yahoo.fr', '+221 77 963 20 18',
   'Les dates proposées chevauchent la session d’examens de mai. Le stage de maîtrise doit commencer après le 15 juin.', 'self',
   now() - interval '40 days', null, null),
  (14, 'Fallou', 'Ndour', 'Lumen Conseil', null, null, null, 'INCLUSION', 'Découverte du conseil en transformation numérique', 'Dakar, Point E',
   pg_temp.j(7, 1), pg_temp.j(7, 31), 'CONFIRME', 'Pierre', 'Mendy', 'Mariama Kane', 'Associée', 'mariama.kane@lumenconseil.sn', null, null, 'self',
   pg_temp.j(6, 2)::timestamptz, pg_temp.j(6, 5)::timestamptz, null)
) v(n, pr, nm, org, propose, o, c, type_stage, sujet, lieu, debut, fin, statut, enc_pr, enc_nm, tuteur, fonction, courriel, tel, motif, cree_par_cle,
    cree, confirme, annule)
cross join lateral (select case when cree_par_cle = 'self' then pg_temp.p(pr, nm) end as par) x
where pg_temp.p(pr, nm) is not null
on conflict do nothing;

-- Conventions : signée et scannée (stages terminés), en cours de signature (PFE à venir), à compléter.
insert into convention_stage (id, stage_id, assurance, indemnite, logement, clause_confidentialite, signee_etudiant_le, signee_organisme_le,
  signee_ecole_le, scan, scan_nom_original, modifie_par_id, cree_le, modifie_le, version)
select pg_temp.id(300 + s), pg_temp.id(200 + s), assurance, indemnite, logement, confid, etu, org, ecole,
  case when scan then pg_temp.id(300 + s) || '.pdf' end, case when scan then 'Convention signée.pdf' end,
  pg_temp.admin(), cree, greatest(cree, coalesce(ecole, org, etu, cree::date)), 0
from (values
  (3, 'AXA Sénégal, police 2027-0112', '150 000 FCFA par mois', 'Aucun', true, current_date - 6, null::date, null::date, false, now() - interval '10 days'),
  (4, 'AXA Sénégal, police 2027-0113', '150 000 FCFA par mois', 'Aucun', true, current_date - 4, current_date - 2, null, false, now() - interval '10 days'),
  (6, 'Assurance de l’école', '60 000 FCFA par mois', 'Aucun', false, pg_temp.j(5, 20), pg_temp.j(5, 22), pg_temp.j(5, 27), true, pg_temp.j(5, 10)::timestamptz),
  (7, 'Assurance de l’école', '60 000 FCFA par mois', 'Aucun', false, pg_temp.j(5, 20), pg_temp.j(5, 22), pg_temp.j(5, 27), true, pg_temp.j(5, 10)::timestamptz),
  (8, 'Assurance de l’école', '60 000 FCFA par mois', 'Aucun', false, pg_temp.j(5, 21), pg_temp.j(5, 22), pg_temp.j(5, 27), true, pg_temp.j(5, 10)::timestamptz),
  (11, null, null, null, false, null, null, null, false, now() - interval '16 days'),
  (14, 'Assurance de l’école', 'Non rémunéré', 'Aucun', false, pg_temp.j(6, 10), pg_temp.j(6, 12), pg_temp.j(6, 16), true, pg_temp.j(6, 6)::timestamptz)
) v(s, assurance, indemnite, logement, confid, etu, org, ecole, scan, cree)
where exists (select 1 from stage where id = pg_temp.id(200 + s))
on conflict do nothing;

-- Évaluations : validée, remise en attente de décision, brouillon de l'organisme, stage non validé.
insert into evaluation_stage (id, stage_id, duree_effective_mois, points_forts, axes_amelioration, observations, appreciation_generale,
  avis_tuteur_valide, saisie_par_ecole, soumise_le, soumise_par_id, stage_valide, decide_le, decide_par_id, modifie_par_id, cree_le, modifie_le, version)
select pg_temp.id(400 + s), pg_temp.id(200 + s), 2.5, forts, axes, obs, appreciation, avis, false, soumise,
  case when soumise is not null then pg_temp.compte('Teranga Télécom') end, valide, decide, case when decide is not null then pg_temp.admin() end,
  pg_temp.compte('Teranga Télécom'), pg_temp.j(9, 1)::timestamptz, coalesce(decide, soumise, pg_temp.j(9, 1)::timestamptz), 0
from (values
  (6, 'Très autonome, a automatisé tout le suivi des incidents en trois semaines.', 'Documenter davantage ses scripts.',
   'Nous lui proposerons volontiers son stage de fin d’études.', 'TRES_SATISFAISANT', true, pg_temp.j(9, 4)::timestamptz, true, pg_temp.j(9, 10)::timestamptz),
  (7, 'Bonne compréhension du réseau, sérieux.', 'Gagner en initiative dans les réunions d’équipe.', null, 'SATISFAISANT', true,
   pg_temp.j(9, 6)::timestamptz, null::boolean, null::timestamptz),
  (8, 'Ponctuel.', null, null, null, null::boolean, null, null, null)
) v(s, forts, axes, obs, appreciation, avis, soumise, valide, decide)
on conflict do nothing;

insert into evaluation_stage_critere (evaluation_id, critere, niveau)
select pg_temp.id(400 + e), c.critere, case when e = 6 then (case when c.rang % 5 = 0 then 'SATISFAISANT' else 'TRES_SATISFAISANT' end)
                                            when c.rang in (10, 11) then 'A_AMELIORER' when c.rang % 3 = 0 then 'TRES_SATISFAISANT' else 'SATISFAISANT' end
from (values (6), (7)) as v(e)
cross join (values (1, 'RESPECT_SECURITE'), (2, 'COMPREHENSION_TACHES'), (3, 'ADAPTATION'), (4, 'CONNAISSANCES_THEORIQUES'),
  (5, 'QUALITE_TRAVAIL'), (6, 'ORGANISATION'), (7, 'AUTONOMIE'), (8, 'DELAIS_OBJECTIFS'), (9, 'MOTIVATION'), (10, 'INITIATIVE'),
  (11, 'COMMUNICATION'), (12, 'TRAVAIL_EQUIPE'), (13, 'SAVOIR_ETRE'), (14, 'PONCTUALITE')) as c(rang, critere)
on conflict do nothing;
insert into evaluation_stage_critere (evaluation_id, critere, niveau)
values (pg_temp.id(408), 'PONCTUALITE', 'TRES_SATISFAISANT'), (pg_temp.id(408), 'RESPECT_SECURITE', 'SATISFAISANT')
on conflict do nothing;

-- Rapports : déposés, en retard (date limite passée, rien de déposé), attendu.
insert into rapport_stage (id, stage_id, date_limite, date_limite_par_id, fichier, nom_original, depose_le, version)
select pg_temp.id(500 + s), pg_temp.id(200 + s), limite, pg_temp.admin(),
  case when depose is not null then pg_temp.id(500 + s) || '.pdf' end, case when depose is not null then nom end, depose, 0
from (values
  (6, pg_temp.j(9, 30), 'Rapport de stage — supervision fibre optique.pdf', pg_temp.j(9, 26)::timestamptz),
  (7, pg_temp.j(9, 30), 'Rapport de stage Omar Badji.pdf', pg_temp.j(9, 30)::timestamptz),
  (8, pg_temp.j(9, 30), null, null::timestamptz),
  (14, current_date + 20, null, null)
) v(s, limite, nom, depose)
on conflict do nothing;

-- Sollicitations : offres de stage au printemps, sujets de PFE la semaine dernière.
insert into sollicitation (id, type, objet, message, envoyee_par_id, envoyee_le) values
 (pg_temp.id(601), 'OFFRES_STAGE', 'Offres de stage d’été pour nos élèves de DIC1 et DIC2',
  'Madame, Monsieur,

Nos élèves de première et de deuxième année du cycle ingénieur recherchent un stage ouvrier ou de maîtrise de deux à trois mois, à partir de la mi-juin.

Vous pouvez publier vos offres sur la plateforme EPT Alumni, rubrique Stages : elles sont vérifiées sous 48 heures.

L’administration des stages de l’EPT', pg_temp.admin(), pg_temp.j(3, 1)::timestamptz),
 (pg_temp.id(602), 'SUJETS_PFE', 'Sujets de projet de fin d’études — promotion sortante',
  'Madame, Monsieur,

Les élèves ingénieurs de DIC3 commencent leur projet de fin d’études dans deux mois. Nous serions heureux de recevoir vos propositions de sujets (quatre à six mois).

L’administration des stages de l’EPT', pg_temp.admin(), now() - interval '6 days')
on conflict do nothing;
insert into sollicitation_destinataire (sollicitation_id, rang, organisme_id, nom, email)
select pg_temp.id(s), r.rang, o.id, o.nom, u.email
from (values (601, 0, 'Teranga Télécom'), (601, 1, 'Ciments de la Petite Côte'), (601, 2, 'Atlantique Logistique Portuaire'),
             (601, 3, 'Sahel Énergie Distribution'), (601, 4, 'Mines du Sénégal oriental'),
             (602, 0, 'Dakar Cloud Services'), (602, 1, 'AéroTech Ingénierie'), (602, 2, 'Génie Nord Consultants'),
             (602, 3, 'Thiès Ingénierie Conseil')) as r(s, rang, nom)
join organisme o on o.nom = r.nom
join lateral (select email from utilisateur where organisme_id = o.id order by date_creation limit 1) u on true
on conflict do nothing;

-- ============================================================================================================
-- 2. MENTORAT
-- ============================================================================================================

-- Programme passé : clos (consultation seule).
update programmes_mentorat set statut = 'CLOS' where titre = 'Préparation aux concours' and date_fin < current_date;

insert into programmes_mentorat (id, titre, description, statut, date_debut, date_fin, responsable_id, cree_le) values
 (pg_temp.id(701), 'Créer son entreprise après l’EPT',
  'Accompagnement de porteurs de projet par des alumni entrepreneurs : de l’idée au premier client. Programme en préparation, ouverture prévue en janvier.',
  'BROUILLON', pg_temp.j(1, 15, 1), pg_temp.j(6, 30, 1), pg_temp.admin(), now() - interval '3 days'),
 (pg_temp.id(702), 'Réussir son projet de fin d’études',
  'Un alumni suit chaque élève de DIC3 pendant son PFE : cadrage du sujet, points d’étape, préparation de la soutenance. Les binômes sont formés, le suivi continue.',
  'EN_COURS', current_date - 120, current_date + 60, pg_temp.admin(), now() - interval '140 days')
on conflict do nothing;

insert into jalons_programme (id, programme_id, ordre, titre, description)
select pg_temp.id(700 + n), pg_temp.id(p), ordre, titre, description
from (values
  (11, 701, 1, 'Valider l’idée', 'Entretiens avec dix clients potentiels.'),
  (12, 701, 2, 'Construire l’offre', 'Proposition de valeur, prix, premiers coûts.'),
  (13, 701, 3, 'Premier client', 'Signer un premier contrat ou une lettre d’intention.'),
  (21, 702, 1, 'Cadrage du sujet', 'Objectifs, livrables et planning validés avec le tuteur.'),
  (22, 702, 2, 'Point à mi-parcours', 'Bilan des résultats et ajustement du planning.'),
  (23, 702, 3, 'Rédaction du mémoire', 'Plan détaillé relu par le mentor.'),
  (24, 702, 4, 'Soutenance blanche', 'Répétition devant le mentor.')
) v(n, p, ordre, titre, description)
on conflict do nothing;

-- Trois mentors disponibles rejoignent le programme en cours, chacun suit un élève de DIC3.
with mentors as (
  select pm.id, row_number() over (order by md5(pm.id::text)) as rang
  from profils_mentor pm join utilisateur u on u.id = pm.utilisateur_id
  where pm.disponible and u.role = 'ALUMNI'
    and exists (select 1 from profil_mentor_domaines d where d.profil_mentor_id = pm.id and d.domaine_id = pg_temp.dom('Carrière & insertion'))
)
insert into participations_programme (id, programme_id, profil_mentor_id, cree_le)
select pg_temp.id(730 + rang), pg_temp.id(702), id, now() - interval '130 days' from mentors where rang <= 3
on conflict do nothing;

insert into mentorats (id, mentore_id, profil_mentor_id, domaine_id, programme_id, objectif, statut, cree_le, repondu_le, cloture_le,
  motif_refus, motif_annulation, version)
select pg_temp.id(740 + v.n), pg_temp.p(v.pr, v.nm), pp.profil_mentor_id, pg_temp.dom('Carrière & insertion'), pg_temp.id(702), v.objectif,
  'ACCEPTEE', now() - interval '118 days', now() - interval '116 days', null, null, null, 0
from (values (1, 'Elhadji', 'Kane', 'Être accompagné pendant mon PFE chez Jàmm Pay, surtout pour la rédaction du mémoire.'),
             (2, 'Mor', 'Tall', 'Cadrer mon PFE sur le banc moteur et préparer la soutenance.'),
             (3, 'Khadim', 'Sall', 'Avoir un regard extérieur sur mon sujet et mon planning.')) v(n, pr, nm, objectif)
join participations_programme pp on pp.id = pg_temp.id(730 + v.n)
where pg_temp.p(v.pr, v.nm) is not null
on conflict do nothing;

-- Étapes atteintes : le premier binôme est à mi-parcours, le deuxième a cadré son sujet, le troisième n'a pas commencé.
insert into progression_jalons (id, mentorat_id, jalon_id, atteint_le, commentaire, valide_par_id)
select pg_temp.id(760 + v.n), pg_temp.id(740 + v.m), pg_temp.id(700 + v.j), now() - make_interval(days => v.jours), v.commentaire,
  (select u.id from profils_mentor pm join utilisateur u on u.id = pm.utilisateur_id join mentorats m on m.profil_mentor_id = pm.id
   where m.id = pg_temp.id(740 + v.m))
from (values (1, 1, 21, 100, 'Sujet et planning validés avec le tuteur de Jàmm Pay.'),
             (2, 1, 22, 35, 'Modèle de détection fonctionnel sur trois mois de données.'),
             (3, 2, 21, 20, 'Planning revu : les essais commencent en janvier.')) v(n, m, j, jours, commentaire)
where exists (select 1 from mentorats where id = pg_temp.id(740 + v.m))
on conflict do nothing;

-- Séances : réalisées, planifiées et annulées dans les mentorats ci-dessus et dans des mentorats acceptés existants.
insert into seances_mentorat (id, mentorat_id, proposee_par_id, debut, duree_minutes, modalite, lieu_ou_lien, statut, compte_rendu, cree_le, modifie_le)
select pg_temp.id(800 + v.n), pg_temp.id(740 + v.m), m.mentore_id, date_trunc('hour', now()) + make_interval(days => v.jours) + interval '18 hours',
  v.duree, v.modalite, v.lieu, v.statut, v.cr, now() - interval '120 days', now() - interval '2 days'
from (values
  (1, 1, -95, 60, 'VISIO', 'https://meet.google.com/pfe-kane-cadrage', 'REALISEE', 'Plan du mémoire arrêté ; prochain point après les premiers résultats.'),
  (2, 1, -60, 45, 'VISIO', 'https://meet.google.com/pfe-kane-suivi', 'ANNULEE', null),
  (3, 1, -33, 60, 'PRESENTIEL', 'Café du Plateau, Dakar', 'REALISEE', 'Résultats encourageants ; prévoir un chapitre sur les limites du modèle.'),
  (4, 1, 9, 60, 'VISIO', 'https://meet.google.com/pfe-kane-redaction', 'PLANIFIEE', null),
  (5, 2, -18, 45, 'TELEPHONE', null, 'REALISEE', 'Planning revu avec le tuteur d’AéroTech.'),
  (6, 2, -4, 45, 'VISIO', 'https://meet.google.com/pfe-tall', 'ANNULEE', null),
  (7, 3, 5, 30, 'TELEPHONE', null, 'PLANIFIEE', null)
) v(n, m, jours, duree, modalite, lieu, statut, cr)
join mentorats m on m.id = pg_temp.id(740 + v.m)
on conflict do nothing;

insert into seances_mentorat (id, mentorat_id, proposee_par_id, debut, duree_minutes, modalite, lieu_ou_lien, statut, compte_rendu, cree_le, modifie_le)
select pg_temp.id(820 + m.rang), m.id, case when m.rang % 2 = 0 then m.mentore_id else m.mentor end,
  date_trunc('hour', now()) - make_interval(days => (3 + m.rang * 4)::int) + interval '19 hours', 45,
  (array['VISIO', 'TELEPHONE', 'PRESENTIEL'])[1 + m.rang % 3], case when m.rang % 3 = 0 then 'https://meet.google.com/mentorat-' || m.rang end,
  'ANNULEE', null, now() - interval '30 days', now() - make_interval(days => (4 + m.rang * 4)::int)
from (select me.id, me.mentore_id, pm.utilisateur_id as mentor, row_number() over (order by me.id) as rang
      from mentorats me join profils_mentor pm on pm.id = me.profil_mentor_id
      where me.statut = 'ACCEPTEE' and me.programme_id is null) m
where m.rang <= 5
on conflict do nothing;

-- ============================================================================================================
-- 3. DIVERS
-- ============================================================================================================

-- Événements annulés.
insert into evenements (id, titre, description, lieu, date_debut, date_fin, audience, nombre_places, officiel_ept, participants_visibles,
  statut, url_image, organisateur_id, cree_le, modifie_le)
values
 (pg_temp.id(901), 'Visite de la centrale solaire de Malicounda',
  'Visite technique de la centrale photovoltaïque avec l’équipe d’exploitation. Annulée : l’exploitant ne peut pas accueillir de groupe pendant les travaux de maintenance. Une nouvelle date sera proposée.',
  'Malicounda, Mbour', date_trunc('day', now()) + interval '12 days 9 hours', date_trunc('day', now()) + interval '12 days 13 hours',
  'ETUDIANTS', 30, true, true, 'ANNULE', null, pg_temp.admin(), now() - interval '25 days', now() - interval '2 days'),
 (pg_temp.id(902), 'Afterwork des alumni de Saint-Louis',
  'Rencontre des alumni installés à Saint-Louis. Annulée faute d’inscrits suffisants ; reportée au premier trimestre.',
  'Saint-Louis, quai Henri-Jay', date_trunc('day', now()) + interval '5 days 19 hours', date_trunc('day', now()) + interval '5 days 22 hours',
  'ALUMNI', null, false, true, 'ANNULE', null,
  (select id from utilisateur where role = 'ALUMNI' and ville_residence = 'Saint-Louis' order by id limit 1), now() - interval '20 days', now() - interval '1 day')
on conflict do nothing;
update evenements set organisateur_id = pg_temp.admin() where id = pg_temp.id(902) and organisateur_id is null;

-- Articles : un brouillon (compte principal), un supprimé par son auteur.
insert into articles (id, titre, resume, contenu, theme, audience, temps_lecture, statut, auteur_id, cree_le, modifie_le, publie_le, url_couverture)
values
 (pg_temp.id(911), 'Ce que j’aurais aimé savoir avant mon premier poste',
  'Brouillon : cinq leçons de mes premières années en entreprise.',
  'Quand je suis sorti de l’EPT en 2016, je pensais que la technique suffirait. Trois ans chez Teranga Télécom m’ont appris le contraire.

(À compléter : la négociation du premier salaire, les revues de code, les réunions…)', 'CARRIERE', 'TOUS', 4, 'BROUILLON',
  'd3000000-0000-4000-8000-000000000001', now() - interval '2 days', now() - interval '3 hours', null, null),
 (pg_temp.id(912), 'Mon stage à Toulouse en 2019',
  'Retour sur un stage de fin d’études dans l’aéronautique.',
  'Article retiré par son auteur.', 'PARCOURS', 'TOUS', 3, 'SUPPRIME',
  (select id from utilisateur where role = 'ALUMNI' and filiere_id = pg_temp.fil('genie aeronautique et aerospatial') order by id limit 1),
  now() - interval '90 days', now() - interval '30 days', now() - interval '88 days', null)
on conflict do nothing;

-- Comptes suspendus : un alumni (signalements répétés) et un visiteur.
update utilisateur set statut_compte = 'SUSPENDU'
where id in ((select id from utilisateur where role = 'VISITEUR' and prenom = 'Moussa' and nom = 'Traoré'),
             (select u.id from utilisateur u where u.role = 'ALUMNI' and u.annee_sortie = 2019
                and not exists (select 1 from mentorats m where m.mentore_id = u.id)
                and not exists (select 1 from profils_mentor pm where pm.utilisateur_id = u.id)
              order by u.id limit 1));

-- Accord résilié (préavis écoulé) et convention annulée (demande retirée par l'organisme).
insert into accord_collaboration (id, organisme_id, convention_id, type, objet, description, nombre_places, date_debut, date_fin, propose_par,
  statut, motif_decision, resiliation_demandee_le, resiliation_demandee_par, date_effet_resiliation, cree_par_id, cree_le, modifie_le, version)
values (pg_temp.id(921), pg_temp.org('Atlantique Logistique Portuaire'), null, 'STAGE', 'Stages de maîtrise en logistique portuaire',
  'Accueil de deux élèves de Génie Industriel chaque été.', 2, current_date - 600, current_date + 500, 'ORGANISME', 'RESILIE', null,
  now() - interval '120 days', 'ORGANISME', current_date - 30, pg_temp.compte('Atlantique Logistique Portuaire'),
  now() - interval '610 days', now() - interval '30 days', 2)
on conflict do nothing;
insert into convention_partenariat (id, organisme_id, objet, domaines, message, origine, statut, motif_decision, date_signature, date_debut, date_fin,
  resiliation_demandee_le, resiliation_demandee_par, date_effet_resiliation, alerte_expiration_envoyee, cree_par_id, creee_le, modifiee_le, version)
values (pg_temp.id(922), pg_temp.org('Mines du Sénégal oriental'), 'Demande de partenariat — maintenance industrielle', 'Maintenance, sécurité au travail',
  'Nous souhaitons accueillir des stagiaires et participer aux jurys de PFE.', 'ORGANISME', 'ANNULEE',
  'Demande retirée par l’organisme : une nouvelle demande sera déposée après la réorganisation de notre service RH.',
  null, null, null, null, null, null, false, pg_temp.compte('Mines du Sénégal oriental'), now() - interval '70 days', now() - interval '50 days', 1)
on conflict do nothing;

-- Mobilité : candidature retenue puis mobilité annulée par le service (place libérée).
insert into candidature_mobilite (id, offre_id, candidat_id, statut, soumise_le, retiree_le, decidee_le, decidee_par_id, rang_attente, version)
select pg_temp.id(931), 'd3200000-0000-4000-8000-000000000102', pg_temp.p('Oumou', 'Dieng'), 'ANNULEE', now() - interval '60 days', null,
  now() - interval '9 days', pg_temp.admin(), null, 2
where pg_temp.p('Oumou', 'Dieng') is not null and exists (select 1 from offre_mobilite where id = 'd3200000-0000-4000-8000-000000000102')
on conflict do nothing;
insert into mobilite (id, sens, statut, type_mobilite, annee_universitaire, organisme_id, participant_id, candidature_id, nom, prenom, email,
  programme_origine, filiere_accueil_id, date_debut, date_fin, motif, creee_par_id, creee_le, version)
select pg_temp.id(932), 'SORTANTE', 'ANNULEE', o.type_mobilite, o.annee_universitaire, o.organisme_id, pg_temp.p('Oumou', 'Dieng'), pg_temp.id(931),
  null, null, null, null, null, null, null,
  'Visa refusé par le consulat : la mobilité est annulée et la place proposée au premier de la liste d’attente.', pg_temp.admin(),
  now() - interval '30 days', 1
from offre_mobilite o
where o.id = 'd3200000-0000-4000-8000-000000000102' and exists (select 1 from candidature_mobilite where id = pg_temp.id(931))
on conflict do nothing;

commit;
