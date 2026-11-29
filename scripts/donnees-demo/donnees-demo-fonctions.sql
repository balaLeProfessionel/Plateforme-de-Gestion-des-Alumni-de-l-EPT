-- Fonctions de l'application que les autres modules ne montraient pas (relevées en comparant le schéma et les enums
-- du backend aux données) :
--  1. fiches des organismes (secteur, statut juridique, effectif, téléphone) et un organisme suspendu ;
--  2. équipe d'administration : deux administrateurs aux responsabilités limitées, à côté du super administrateur ;
--  3. journal de l'administration : les types d'action manquants ;
--  4. motifs d'annulation des mentorats, aperçus de liens dans le fil, déclarations de situation reportées,
--     diplômes de licence et de mastère, formations de type séminaire ou autre ;
--  5. offre de stage de recherche, images des offres de stage (fichiers copiés par charger.sh) ;
--  6. partenariats et mobilités : résiliation à l'initiative de l'école, actions d'historique manquantes, pièce
--     « autre », offre ouverte à tous ;
--  7. pièces jointes dans la messagerie (PDF générés et photos copiés par charger.sh) ;
--  8. notifications de chaque type (compte, emploi, événement, mentorat, message, mobilité, partenariat), tirées des
--     données ci-dessus : la cloche ne montrait que les enquêtes.
-- Identifiants stables préfixés d3700000. Dates relatives au jour du chargement. Rejouable.
\set ON_ERROR_STOP on
begin;

create function pg_temp.p(prenom text, nom text) returns uuid language sql as
  $$ select id from utilisateur where utilisateur.prenom = p.prenom and utilisateur.nom = p.nom order by date_creation limit 1 $$;
create function pg_temp.org(n text) returns uuid language sql as $$ select id from organisme where nom = n $$;
create function pg_temp.compte(n text) returns uuid language sql as
  $$ select u.id from utilisateur u join organisme o on o.id = u.organisme_id where o.nom = n order by u.date_creation limit 1 $$;
create function pg_temp.id(n bigint) returns uuid language sql as
  $$ select ('d3700000-0000-4000-8000-' || lpad(n::text, 12, '0'))::uuid $$;
-- Entier stable tiré d'un texte (choix déterministes).
create function pg_temp.h(t text) returns int language sql immutable as $$ select abs(hashtext(t)) $$;
create function pg_temp.admin() returns uuid language sql as $$ select 'f7de9858-2346-53fe-a544-d2cc267a6f17'::uuid $$;

-- ============================================================================================================
-- 1. Fiches des organismes
-- ============================================================================================================
update organisme o set
  secteur = coalesce(o.secteur, case
    when t ~ '(btp|batiment|travaux|construction|genie civil|geotechn|ciment|bureau d etudes|ingenierie conseil)' then
      case when t ~ 'ciment' then 'INDUSTRIE' when t ~ '(conseil|consultants|ingenierie)' then 'CONSEIL' else 'BTP' end
    when t ~ '(energie|electricite|solaire|renouvelable)' then 'ENERGIE'
    when t ~ '(eau|assainissement|environnement|hydraul)' then 'EAU_ENVIRONNEMENT'
    when t ~ '(mine|minier|extractive)' then 'MINES'
    when t ~ '(aero|aviation|spatial|aeroport)' then 'AERONAUTIQUE'
    when t ~ '(telecom|operateur)' then 'TELECOMS'
    when t ~ '(paiement|banque|finance|assurance|cash|fintech|comptab)' then 'BANQUE_FINANCE'
    when t ~ '(cloud|logiciel|numerique|donnees|data|digital|informatique|web|services)' then 'NUMERIQUE'
    when t ~ '(agri|agro|alimentaire)' then 'AGRO'
    when t ~ '(logistique|portuaire|transport|distribution|garage)' then 'TRANSPORT_LOGISTIQUE'
    when t ~ '(conseil|consult)' then 'CONSEIL'
    when t ~ '(universite|institut|ecole|scolaire|enseignement|recherche)' then 'ENSEIGNEMENT_RECHERCHE'
    when t ~ '(agence|ministere|direction|collectivite)' then 'ADMINISTRATION'
    else 'AUTRE' end),
  statut_juridique = coalesce(o.statut_juridique, case
    when o.type_organisme = 'ENTREPRISE' then (array['SA', 'SARL', 'SARL', 'SAS', 'SUARL'])[1 + pg_temp.h(o.nom || 'statut') % 5]
    when o.type_organisme in ('INSTITUTION_PUBLIQUE', 'ETABLISSEMENT_ENSEIGNEMENT') or t ~ '(universite|institut|polytechnique|agence|direction)' then 'Établissement public'
    else 'Association' end),
  tranche_effectif = coalesce(o.tranche_effectif, case
    when o.nom in ('Amazon Web Services', 'Teranga Télécom', 'Ciments de la Petite Côte', 'Mines du Sénégal oriental',
                   'Institut d’études supérieures de Paris', 'Université du Québec à Trois-Rives') then '200+'
    else (array['1-10', '11-50', '11-50', '50-200', '50-200', '200+'])[1 + pg_temp.h(o.nom || 'effectif') % 6] end),
  telephone = coalesce(o.telephone, case o.pays
    when 'France' then '+33 1 ' || lpad((pg_temp.h(o.nom) % 100)::text, 2, '0') || ' ' || lpad((pg_temp.h(o.nom || 'a') % 100)::text, 2, '0')
                       || ' ' || lpad((pg_temp.h(o.nom || 'b') % 100)::text, 2, '0') || ' ' || lpad((pg_temp.h(o.nom || 'c') % 100)::text, 2, '0')
    when 'Canada' then '+1 819 ' || lpad((pg_temp.h(o.nom) % 1000)::text, 3, '0') || '-' || lpad((pg_temp.h(o.nom || 'a') % 10000)::text, 4, '0')
    else '+221 33 8' || lpad((pg_temp.h(o.nom) % 100)::text, 2, '0') || ' ' || lpad((pg_temp.h(o.nom || 'a') % 100)::text, 2, '0')
         || ' ' || lpad((pg_temp.h(o.nom || 'b') % 100)::text, 2, '0') end)
from (select id, lower(translate(coalesce(secteur_activite, '') || ' ' || nom || ' ' || coalesce(type_organisme, ''),
        'àâäéèêëîïôöùûüçÀÂÉÈÊÎÔÙÛÇ’''', 'aaaeeeeiioouuucAAEEEIOUUC  ')) as t from organisme) x
where x.id = o.id;

-- Un organisme suspendu : cabinet de recrutement qui publiait des offres trompeuses (frais d'inscription demandés).
insert into organisme (id, nom, type_organisme, secteur_activite, secteur, adresse, pays, statut_validation, etablissement_ept, description,
  statut_juridique, tranche_effectif, telephone, date_creation)
values (pg_temp.id(10), 'Prestige Recrutement Afrique', 'ENTREPRISE', 'Recrutement et placement', 'CONSEIL', 'Dakar, Liberté 6', 'Sénégal',
  'SUSPENDU', false, 'Cabinet de placement. Compte suspendu après des signalements d’offres demandant des frais d’inscription.',
  'SUARL', '1-10', '+221 78 301 52 90', now() - interval '95 days')
on conflict do nothing;
insert into utilisateur (id, email, email_verifie, password, doit_changer_mot_de_passe, mot_de_passe_defini, connexion_google_par_adresse,
  recherche_publique, prenom, nom, role, statut_compte, organisme_id, date_creation)
values (pg_temp.id(11), 'prestige-recrutement@demo.ept-alumni.invalid', true, '!', false, true, false, false,
  null, 'Prestige Recrutement Afrique', 'ORGANISME', 'SUSPENDU', pg_temp.id(10), now() - interval '95 days')
on conflict do nothing;

-- Logos des organismes qui n'en avaient pas (dessinés par generer-visuels.py d'après visuels-logos-complements.json)
-- et vrai logo de l'école.
update organisme o set logo_url = '/api/photos/' || v.fichier
from (values
 ('Amazon Web Services', '1af4c030-c89e-5135-aaba-06489bced34e.jpg'),
 ('Université du Québec à Trois-Rives', '80b5e73c-d1e0-56bf-a21e-8fa3ef39d706.jpg'),
 ('Cabinet Ndiaye Comptabilité', 'ab0014d2-fcb3-56ca-ab7e-aa74697898e0.jpg'),
 ('Sahel Numérique', '3bc13c1c-bd64-508f-aafb-8afeda5353da.jpg'),
 ('Garage Mbaye et Fils', 'c8e66d7a-e52f-535d-a616-e1632cc6b525.jpg'),
 ('Groupe scolaire Les Pédagogues', '29561d21-f3f4-5460-a25a-545ef2e61744.jpg'),
 ('Kaolack Distribution', '5ab7532c-325c-5e78-a698-9bc95bb1c42c.jpg'),
 ('Studio Digital Teranga', 'a3cf8ac3-55ee-51b8-a0fb-b83657586a0a.jpg'),
 ('Cash Rapide Afrique', '4cbb1b73-95f5-5e77-a10e-831a1a374b2a.jpg'),
 ('Prestige Recrutement Afrique', 'a3688410-9a7a-54a5-a545-eca8b9d2a727.jpg'),
 ('École Polytechnique de Thiès (EPT)', '35da4dd0-04b7-5395-adbb-9bd1177610c3.jpg')
) v(nom, fichier)
where o.nom = v.nom and o.logo_url is null;

-- ============================================================================================================
-- 2. Équipe d'administration
-- ============================================================================================================
insert into utilisateur (id, email, email_verifie, password, doit_changer_mot_de_passe, mot_de_passe_defini, connexion_google_par_adresse,
  recherche_publique, prenom, nom, role, statut_compte, poste_actuel, ville_residence, telephone, date_creation)
values
 (pg_temp.id(1), 'moustapha.sarr@demo.ept-alumni.invalid', true, '!', false, true, false, false, 'Moustapha', 'Sarr', 'ADMIN', 'ACTIF',
  'Responsable des stages et des relations entreprises', 'Thiès', '+221 77 534 18 62', now() - interval '320 days'),
 (pg_temp.id(2), 'adja.diop@demo.ept-alumni.invalid', true, '!', false, true, false, false, 'Adja', 'Diop', 'ADMIN', 'ACTIF',
  'Chargée de communication et de la vie associative', 'Thiès', '+221 76 820 44 15', now() - interval '150 days')
on conflict do nothing;

insert into utilisateur_permission_admin (utilisateur_id, permission)
select pg_temp.id(a), p from (values
  (1, 'CONSULTER_TABLEAU_DE_BORD'), (1, 'GERER_STAGES'), (1, 'GERER_PARTENARIATS'), (1, 'GERER_MOBILITES'), (1, 'GERER_OFFRES_EMPLOI'),
  (2, 'CONSULTER_TABLEAU_DE_BORD'), (2, 'PUBLIER_ANNONCES'), (2, 'MODERER_PUBLICATIONS'), (2, 'GERER_EVENEMENTS'), (2, 'GERER_COMMUNAUTES'),
  (2, 'GERER_ENQUETES'), (2, 'GERER_MENTORAT'), (2, 'GERER_COMPTES'), (2, 'CONSULTER_JOURNAL')) v(a, p)
where not exists (select 1 from utilisateur_permission_admin x where x.utilisateur_id = pg_temp.id(a) and x.permission = v.p);

-- ============================================================================================================
-- 3. Journal de l'administration : actions manquantes
-- ============================================================================================================
insert into actions_admin (id, admin_id, cible_id, type, details, motif, date_action)
select pg_temp.id(100 + n), pg_temp.admin(), cible, type, details, motif, now() - make_interval(days => jours)
from (values
  (1, pg_temp.id(1), 'MODIFICATION_RESPONSABILITES', 'Stages, Partenariats, Mobilités, Offres d’emploi', null::text, 318),
  (2, pg_temp.id(2), 'MODIFICATION_RESPONSABILITES', 'Annonces, Modération, Événements, Communautés, Enquêtes, Mentorat, Comptes, Journal', null, 148),
  (3, pg_temp.id(2), 'MODIFICATION_RESPONSABILITES', 'Ajout : Enquêtes', null, 40),
  (4, (select id from utilisateur where role = 'VISITEUR' and statut_compte = 'ACTIF' order by id limit 1), 'REFUS_INSCRIPTION', 'Inscription en tant qu’alumni',
   'Aucun diplôme de l’EPT au nom indiqué : le compte reste visiteur.', 64),
  (5, (select id from utilisateur where role = 'ALUMNI' and annee_sortie = 2013 order by id limit 1), 'MODIFICATION_IDENTITE', 'Nom d’usage corrigé à la demande du membre (pièce d’identité fournie)', null, 27),
  (6, pg_temp.p('Abdoulaye', 'Sow'), 'RETRAIT_CHEF_DEPARTEMENT', 'Génie Électromécanique',
   'Fin du mandat ; le département est confié à Ousmane Badji.', 75),
  (7, pg_temp.compte('Atlantique Logistique Portuaire'), 'RETRAIT_OFFRE_EMPLOI', 'Conducteur de travaux portuaires',
   'Offre signalée trois fois : le poste n’existait plus.', 12),
  (8, pg_temp.compte('Atlantique Logistique Portuaire'), 'CLASSEMENT_SIGNALEMENTS_OFFRE_EMPLOI', 'Conducteur de travaux portuaires', null, 12),
  (9, pg_temp.id(11), 'SUSPENSION', 'Prestige Recrutement Afrique',
   'Offres trompeuses : des frais d’inscription étaient demandés aux candidats.', 20)
) v(n, cible, type, details, motif, jours)
where cible is not null
on conflict do nothing;
-- Les actions des nouveaux administrateurs apparaissent aussi au journal.
insert into actions_admin (id, admin_id, cible_id, type, details, motif, date_action)
select pg_temp.id(120 + n), pg_temp.id(a), cible, type, details, null, now() - make_interval(days => jours)
from (values
  (1, 2, (select id from utilisateur where role = 'ALUMNI' and statut_compte = 'ACTIF' order by md5(id::text) limit 1), 'VALIDATION_INSCRIPTION', null::text, 6),
  (2, 2, (select id from utilisateur where role = 'ALUMNI' and statut_compte = 'ACTIF' order by md5(id::text) offset 1 limit 1), 'VALIDATION_INSCRIPTION', null, 3),
  (3, 1, pg_temp.compte('Mines du Sénégal oriental'), 'VALIDATION_INSCRIPTION', null, 90)
) v(n, a, cible, type, details, jours)
where cible is not null
on conflict do nothing;

-- ============================================================================================================
-- 4. Détails qui manquaient
-- ============================================================================================================
-- Motifs d'annulation des mentorats annulés.
update mentorats m set motif_annulation = (array[
    'Je pars en stage à l’étranger pour six mois, je reprendrai contact à mon retour.',
    'Mon emploi du temps du semestre ne me laisse pas le temps de m’investir correctement.',
    'J’ai trouvé un mentor dans mon entreprise de stage.',
    'Demande envoyée par erreur, je voulais choisir le domaine « Gestion de projet ».',
    'Changement d’orientation : je prépare finalement les concours.'])[1 + pg_temp.h(m.id::text) % 5]
where m.statut = 'ANNULEE' and m.motif_annulation is null;

-- Aperçus de liens dans le fil (lien partagé par l'auteur).
with cibles as (
  select id, row_number() over (order by md5(id::text)) as rang from publications
  where statut = 'PUBLIE' and type in ('PUBLICATION', 'ANNONCE_OFFICIELLE', 'APPEL_PROJET') and url_image is null and lien_url is null
)
update publications p set lien_url = l.url, lien_titre = l.titre, lien_description = l.description, lien_site = l.site
from cibles c join (values
  (1, 'https://www.ept.sn', 'École polytechnique de Thiès', 'Formation d’ingénieurs de conception depuis 1973 : génie civil, électromécanique, informatique et télécommunications, industriel, aéronautique.', 'ept.sn'),
  (2, 'https://www.campusfrance.org/fr', 'Campus France — Étudier en France', 'Procédures, bourses et programmes pour les étudiants internationaux.', 'campusfrance.org'),
  (3, 'https://www.coursera.org', 'Coursera — Cours en ligne des grandes universités', 'Des milliers de cours et de certificats en science des données, informatique, gestion de projet…', 'coursera.org'),
  (4, 'https://www.who.int/fr', 'Organisation mondiale de la santé', 'Informations et recommandations de santé publique.', 'who.int')
) l(rang, url, titre, description, site) on l.rang = c.rang
where p.id = c.id;

-- Déclarations de situation reportées : alumni sans situation déclarée, qui ont choisi « me le redemander plus tard ».
update utilisateur u set situation_reportee_jusqu_au = current_date + (7 + pg_temp.h(u.id::text) % 60)
where u.id in (select u2.id from utilisateur u2
               where u2.role = 'ALUMNI' and u2.statut_compte = 'ACTIF'
                 and not exists (select 1 from situation_post_diplome s where s.utilisateur_id = u2.id)
               order by md5(u2.id::text) limit 6)
  and u.situation_reportee_jusqu_au is null;

-- Diplômes : quelques licences (anciens cycles courts) et mastères spécialisés.
update utilisateur set diplome = 'LICENCE'
where id in (select id from utilisateur where role = 'ALUMNI' and diplome = 'INGENIEUR' and annee_sortie <= 2008 order by md5(id::text) limit 3);
update utilisateur set diplome = 'MASTERE'
where id in (select id from utilisateur where role = 'ALUMNI' and diplome = 'INGENIEUR' and annee_sortie between 2012 and 2020 order by md5(id::text || 'mastere') limit 3);

-- Formations de type séminaire et autre.
insert into formation (id, utilisateur_id, organisme_id, libelle, type_formation, date_debut, date_fin, est_stage, est_valide, description)
select pg_temp.id(200 + v.n), u.id, coalesce(pg_temp.org(v.org), pg_temp.org('Université du littoral Atlantique')), v.libelle, v.type,
  current_date - (v.jours + 3), current_date - v.jours, false, true, v.description
from (values
  (1, 'SEMINAIRE', 'Séminaire « Leadership des femmes ingénieures »', 'Institut d’études supérieures de Paris', 120, 'Trois jours d’ateliers sur la prise de parole et la négociation.'),
  (2, 'SEMINAIRE', 'Séminaire sur la sécurité des barrages', 'Université du littoral Atlantique', 300, 'Organisé avec l’Organisation pour la mise en valeur du fleuve Sénégal.'),
  (3, 'AUTRE', 'Formation au secourisme (PSC1)', 'Université du littoral Atlantique', 500, 'Premiers secours en équipe.'),
  (4, 'AUTRE', 'Bootcamp entrepreneuriat', 'Sahel Numérique', 200, 'Huit semaines pour passer de l’idée au prototype.'),
  (5, 'SEMINAIRE', 'Séminaire BIM et maquette numérique', 'Thiès Ingénierie Conseil', 80, 'Usage du BIM sur les chantiers d’infrastructures.')
) v(n, type, libelle, org, jours, description)
join lateral (select id from utilisateur where role = 'ALUMNI' and statut_compte = 'ACTIF' order by md5(id::text || v.n) limit 1) u on true
on conflict do nothing;

-- ============================================================================================================
-- 5. Stages : offre de recherche, images des offres
-- ============================================================================================================
insert into offre_stage (id, organisme_id, titre, description, competences, duree_mois, type_stage, lieu, date_debut_prevue,
  nombre_places, date_limite_candidature, statut, motif_decision, creee_par_id, creee_le, publiee_le, liste_publiee_le, version)
select pg_temp.id(301), pg_temp.org('Université du littoral Atlantique'), 'Modélisation de l’érosion côtière à Saint-Louis',
  'Stage de recherche au laboratoire d’hydraulique : calibrer un modèle d’évolution du trait de côte avec les relevés de dix ans de campagnes.',
  'Hydraulique, Python, méthodes numériques', 3, 'RECHERCHE', 'Saint-Louis', date_trunc('month', current_date + interval '2 months')::date,
  1, current_date + 35, 'PUBLIEE', null, coalesce(pg_temp.compte('Université du littoral Atlantique'), pg_temp.admin()),
  now() - interval '5 days', now() - interval '4 days', null, 0
where pg_temp.org('Université du littoral Atlantique') is not null
on conflict do nothing;

-- Images 16:9 : on reprend des photos d'événements déjà en place (charger.sh copie evenements/<fichier> vers
-- offres/<fichier>), pour les offres publiées des organismes qui en mettraient une.
with images as (
  select split_part(url_image, '/', 4) as fichier, row_number() over (order by url_image) as rang
  from evenements where url_image like '/api/evenement-images/%'
), offres as (
  select id, row_number() over (order by creee_le desc) as rang from offre_stage
  where statut in ('PUBLIEE', 'LISTE_PUBLIEE') and url_image is null
)
update offre_stage o set url_image = '/api/offre-images/' || i.fichier
from offres x join images i on i.rang = 2 + x.rang * 3
where o.id = x.id and x.rang <= 6;

-- ============================================================================================================
-- 6. Partenariats et mobilités
-- ============================================================================================================
-- Accord en vigueur, résiliation demandée par l'école (préavis en cours).
insert into accord_collaboration (id, organisme_id, convention_id, type, objet, description, nombre_places, date_debut, date_fin, propose_par,
  statut, motif_decision, resiliation_demandee_le, resiliation_demandee_par, date_effet_resiliation, cree_par_id, cree_le, modifie_le, version)
select pg_temp.id(401), pg_temp.org('Génie Nord Consultants'), null, 'STAGE', 'Stages de PFE en géotechnique',
  'Deux PFE par an au bureau d’études de Saint-Louis.', 2, current_date - 400, current_date + 700, 'ECOLE', 'ACTIF', null,
  now() - interval '20 days', 'ECOLE', current_date + 70, pg_temp.admin(), now() - interval '410 days', now() - interval '20 days', 3
where pg_temp.org('Génie Nord Consultants') is not null
on conflict do nothing;

-- Historique : actions qui n'apparaissaient pas.
insert into historique_accord (id, accord_id, action, date_action, details, motif, auteur_id)
select pg_temp.id(500 + v.n), a.id, v.action, now() - make_interval(days => v.jours), v.details, v.motif, pg_temp.admin()
from (values
  (1, 'MODIFICATION', 'Nombre de places : 1 → 2', null::text, 200),
  (2, 'AJOUT_PIECE', 'Annexe pédagogique.pdf', null, 190),
  (3, 'RETRAIT_PIECE', 'Brouillon annexe.pdf', null, 189),
  (4, 'ANNULATION_RESILIATION', null, 'Accord trouvé sur le calendrier : l’accord continue.', 60),
  (5, 'RESILIATION_EFFECTIVE', null, 'Fin du préavis de trois mois.', 30)
) v(n, action, details, motif, jours)
join lateral (select id from accord_collaboration where id::text like 'd33%' and statut in ('ACTIF', 'RESILIE')
              order by (v.action = 'RESILIATION_EFFECTIVE') desc, id limit 1) a on true
on conflict do nothing;

insert into historique_convention (id, convention_id, action, date_action, details, motif, auteur_id)
select pg_temp.id(520 + v.n), c.id, v.action, now() - make_interval(days => v.jours), v.details, v.motif, coalesce(v.auteur, pg_temp.admin())
from (values
  (1, 'MODIFICATION_DEMANDE', 'Domaines précisés : maintenance, sécurité au travail', null::text, 65, null::uuid),
  (2, 'ANNULATION', null, 'Demande retirée par l’organisme.', 50, null),
  (3, 'MODIFICATION', 'Date de fin repoussée d’un an', null, 120, null),
  (4, 'VISIBILITE', 'Convention affichée sur la page des partenaires', null, 110, null),
  (5, 'RETRAIT_PIECE', 'Projet de convention v1.pdf', null, 115, null),
  (6, 'ANNULATION_RESILIATION', null, 'Le partenaire renonce à la résiliation.', 45, null)
) v(n, action, details, motif, jours, auteur)
join lateral (select id from convention_partenariat
              where (v.action in ('MODIFICATION_DEMANDE', 'ANNULATION') and statut = 'ANNULEE')
                 or (v.action not in ('MODIFICATION_DEMANDE', 'ANNULATION') and statut = 'ACTIVE')
              order by id limit 1) c on true
on conflict do nothing;

insert into historique_mobilite (id, objet, objet_id, action, date_action, details, motif, auteur_id)
select pg_temp.id(540 + v.n), v.objet, x.id, v.action, now() - make_interval(days => v.jours), v.details, null, coalesce(x.auteur, pg_temp.admin())
from (values
  (1, 'CANDIDATURE', 'SOUMISSION_CANDIDATURE', null::text, 60, 'ANNULEE'),
  (2, 'CANDIDATURE', 'PROMOTION_LISTE_ATTENTE', 'Place libérée par une mobilité annulée', 8, 'RETENUE'),
  (3, 'MOBILITE', 'MODIFICATION_ACCUEIL', 'Filière d’accueil : Génie Électromécanique', 25, 'PROPOSEE')
) v(n, objet, action, details, jours, statut)
join lateral (
  select c.id, c.candidat_id as auteur from candidature_mobilite c where v.objet = 'CANDIDATURE' and c.statut = v.statut
  union all
  select m.id, null::uuid from mobilite m where v.objet = 'MOBILITE' and m.statut = v.statut and m.sens = 'ENTRANTE'
  order by 1 limit 1) x on true
on conflict do nothing;

-- Offre ouverte à tous (étudiants et enseignants), avec une pièce demandée « autre ».
update offre_mobilite set public_vise = 'TOUS'
where id = (select id from offre_mobilite where statut = 'PUBLIEE' and public_vise <> 'TOUS' order by id limit 1)
  and not exists (select 1 from offre_mobilite where public_vise = 'TOUS');
insert into offre_mobilite_piece_demandee (offre_id, type_piece)
select id, 'AUTRE' from offre_mobilite where public_vise = 'TOUS'
on conflict do nothing;

-- ============================================================================================================
-- 7. Pièces jointes dans la messagerie (fichier sous messagerie/<identifiant>, posé par charger.sh)
-- ============================================================================================================
with conv as (
  -- Conversations directes du compte principal et de quelques membres, et un groupe privé.
  select c.id, c.type, row_number() over (order by c.type, md5(c.id::text)) as rang,
    (select array_agg(pc.utilisateur_id order by pc.utilisateur_id) from participants_conversation pc where pc.conversation_id = c.id) as membres
  from conversations c
  where c.categorie is null and exists (select 1 from messages m where m.conversation_id = c.id)
), pj(n, rang, fichier_type, nom, taille, texte, jours) as (values
  (1, 1, 'application/pdf', 'CV Omar Badji.pdf', 148213, 'Voici mon CV, si vous avez cinq minutes pour me dire ce que vous en pensez. Merci !', 9),
  (2, 2, 'application/pdf', 'Fiche de poste - Ingénieur data.pdf', 96530, 'La fiche du poste dont je t’ai parlé, les candidatures ferment fin du mois.', 6),
  (3, 3, 'image/jpeg', 'photo_soiree.jpg', 412807, 'Quelques photos de samedi 📸', 4),
  (4, 4, 'application/pdf', 'Rapport de stage - version relue.pdf', 1203451, 'J’ai intégré tes remarques, dis-moi si la conclusion te va.', 11),
  (5, 5, 'image/jpeg', 'chantier_semaine12.jpg', 388120, 'L’avancement du chantier cette semaine.', 3),
  (6, 6, 'application/pdf', 'Convention de stage signée.pdf', 254300, 'Convention signée de mon côté, je l’envoie aussi à l’école.', 15),
  (7, 7, 'application/pdf', 'Compte rendu réunion du bureau.pdf', 88214, 'Le compte rendu de la réunion d’hier.', 2),
  (8, 8, 'image/jpeg', 'affiche_tournoi.jpg', 356022, 'L’affiche du tournoi, partagez autour de vous !', 5)
)
insert into messages (id, conversation_id, auteur_id, contenu, envoye_le, systeme, supprime_le,
  piece_jointe_fichier, piece_jointe_nom, piece_jointe_type, piece_jointe_taille)
select pg_temp.id(600 + pj.n), conv.id, conv.membres[1 + pg_temp.h(pj.nom) % array_length(conv.membres, 1)], pj.texte,
  date_trunc('minute', now() - make_interval(days => pj.jours, hours => 3 + pj.n)), false, null,
  pg_temp.id(600 + pj.n)::text, pj.nom, pj.fichier_type, pj.taille
from pj join conv on conv.rang = pj.rang
on conflict do nothing;

-- ============================================================================================================
-- 8. Notifications de chaque type (lues au-delà de cinq jours)
-- ============================================================================================================
create temporary table notif (destinataire uuid, type text, titre text, message text, lien text, le timestamptz) on commit drop;

-- Mentorat : demandes reçues (mentors), réponses (mentorés).
insert into notif
select pm.utilisateur_id, 'MENTORAT', 'Nouvelle demande de mentorat',
  e.prenom || ' ' || e.nom || ' souhaite être accompagné(e) en « ' || d.libelle || ' »' ||
    coalesce(' dans le cadre du programme « ' || pr.titre || ' ».', '.'), '/mentorat/mentores', m.cree_le
from mentorats m join profils_mentor pm on pm.id = m.profil_mentor_id join utilisateur e on e.id = m.mentore_id
join domaines_mentorat d on d.id = m.domaine_id left join programmes_mentorat pr on pr.id = m.programme_id
where m.statut = 'EN_ATTENTE';
insert into notif
select m.mentore_id, 'MENTORAT',
  case m.statut when 'REFUSEE' then 'Demande de mentorat refusée' else 'Demande de mentorat acceptée' end,
  case m.statut when 'REFUSEE' then coalesce('Motif : ' || m.motif_refus, 'Aucun motif précisé.')
       else u.prenom || ' ' || u.nom || ' a accepté de vous accompagner.' end,
  case m.statut when 'REFUSEE' then '/mentorat/mentorats' else '/mentorat/suivi/' || m.id end, m.repondu_le
from mentorats m join profils_mentor pm on pm.id = m.profil_mentor_id join utilisateur u on u.id = pm.utilisateur_id
where m.statut in ('ACCEPTEE', 'REFUSEE') and m.repondu_le > now() - interval '90 days';

-- Emploi : décisions sur les candidatures.
insert into notif
select c.candidat_id, 'EMPLOI', 'Candidature ' || l.libelle,
  'Votre candidature à « ' || o.titre || ' » chez ' || coalesce(org.nom, o.nom_entreprise) || ' est ' || l.libelle || '.',
  '/offres-emploi/' || o.id, coalesce((select max(h.change_le) from historique_candidature_emploi h where h.candidature_id = c.id), c.envoyee_le + interval '3 days')
from candidature_emploi c join offre_emploi o on o.id = c.offre_id left join organisme org on org.id = o.organisme_id
join (values ('PRESELECTIONNEE', 'présélectionnée'), ('ENTRETIEN', 'retenue pour un entretien'), ('RETENUE', 'retenue'),
             ('NON_RETENUE', 'non retenue')) l(statut, libelle) on l.statut = c.statut;

-- Événements : inscrits aux événements annulés.
insert into participations_evenement (id, evenement_id, utilisateur_id, reponse, repondu_le)
select md5('participation/' || e.id || '/' || u.id)::uuid, e.id, u.id, 'PARTICIPERA', e.cree_le + interval '2 days'
from evenements e
join lateral (select id from utilisateur where role = case when e.audience = 'ALUMNI' then 'ALUMNI' else 'ETUDIANT' end
                and statut_compte = 'ACTIF' order by md5(id::text || e.id::text) limit 7) u on true
where e.statut = 'ANNULE'
on conflict do nothing;
insert into notif
select pe.utilisateur_id, 'EVENEMENT', 'Événement annulé', '« ' || e.titre || ' » est annulé.', '/evenements/' || e.id, e.modifie_le
from participations_evenement pe join evenements e on e.id = pe.evenement_id
where e.statut = 'ANNULE' and pe.reponse = 'PARTICIPERA';

-- Messages : premier message non lu d'une conversation directe ou d'un groupe privé (pas des communautés).
insert into notif
select distinct on (pc.utilisateur_id, m.conversation_id) pc.utilisateur_id, 'MESSAGE', 'Nouveau message',
  a.prenom || ' ' || a.nom || case when c.type = 'GROUPE' then ' a écrit dans « ' || c.nom || ' ».' else ' vous a écrit.' end,
  '/messagerie/' || m.conversation_id, m.envoye_le
from messages m join conversations c on c.id = m.conversation_id and c.categorie is null
join participants_conversation pc on pc.conversation_id = m.conversation_id and pc.utilisateur_id <> m.auteur_id
join utilisateur a on a.id = m.auteur_id
where not m.systeme and m.envoye_le > coalesce(pc.dernier_lu_le, '-infinity')
order by pc.utilisateur_id, m.conversation_id, m.envoye_le;

-- Mobilité : décisions sur les candidatures.
insert into notif
select c.candidat_id, 'MOBILITE', 'Candidature ' || l.libelle,
  'Votre candidature à « ' || o.titre || ' » est ' || l.libelle || '.', '/mobilites/mes-candidatures', c.decidee_le
from candidature_mobilite c join offre_mobilite o on o.id = c.offre_id
join (values ('RETENUE', 'retenue'), ('NON_RETENUE', 'non retenue'), ('LISTE_ATTENTE', 'sur liste d’attente'),
             ('ANNULEE', 'annulée')) l(statut, libelle) on l.statut = c.statut
where c.decidee_le is not null;

-- Partenariat : réponses de l'école aux organismes.
insert into notif
select u.id, 'PARTENARIAT', l.titre, l.message || ' « ' || c.objet || ' ».', '/partenariats/conventions/' || c.id, c.modifiee_le
from convention_partenariat c
join (values ('EN_EXAMEN', 'Demande de partenariat en examen', 'Le service des Relations extérieures examine votre demande'),
             ('EN_NEGOCIATION', 'Convention en négociation', 'Votre demande est acceptée : la convention est en négociation'),
             ('REFUSEE', 'Demande de partenariat refusée', 'L’école ne donne pas suite à votre demande'),
             ('ACTIVE', 'Convention signée', 'La convention est active')) l(statut, titre, message) on l.statut = c.statut
join lateral (select id from utilisateur where organisme_id = c.organisme_id order by date_creation limit 1) u on true;

-- Compte : désignations, responsabilités, suspensions.
insert into notif
select chef_id, 'COMPTE', 'Vous êtes chef de département sur EPT Alumni',
  'Vous êtes désormais chef du département ' || f.nom || '.', '/profil', designe_le
from chef_departement cd join filiere f on f.id = cd.filiere_id;
insert into notif
select id, 'COMPTE', 'Vos responsabilités sur EPT Alumni ont changé', 'Vos rubriques d’administration ont été mises à jour.', '/admin', date_creation + interval '1 hour'
from utilisateur where id in (pg_temp.id(1), pg_temp.id(2));
insert into notif
select id, 'COMPTE', 'Votre compte est suspendu', 'Contactez l’administration de l’EPT pour en savoir plus.', null, now() - interval '10 days'
from utilisateur where statut_compte = 'SUSPENDU';

insert into notifications (id, destinataire_id, type, titre, message, lien, lue, cree_le)
select md5('notification/' || destinataire || '/' || type || '/' || titre || '/' || coalesce(lien, '') || '/' || message)::uuid,
  destinataire, type, left(titre, 255), left(message, 1000), lien, le < now() - interval '5 days', le
from notif where destinataire is not null and le is not null and le <= now()
on conflict do nothing;

commit;
