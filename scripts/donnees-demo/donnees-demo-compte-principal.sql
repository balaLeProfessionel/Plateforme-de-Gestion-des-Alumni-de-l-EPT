-- Compte principal de la démonstration : Ibrahima Faye, alumni GIT 2016, ingénieur logiciel senior chez Jàmm Pay.
-- C'est le compte de la vidéo : le chargeur de demo/ le passe comme « compte modèle », il reçoit donc des messages
-- non lus, rejoint des communautés, candidate à des offres d'emploi et voit les enquêtes qui le concernent.
-- Variable psql : compte_modele (mot de passe recopié ; la pile de démonstration le remplace ensuite).
-- Identifiants stables (préfixe d3000000) : rejouable sans doublon.
\set ON_ERROR_STOP on
begin;

insert into utilisateur (id, email, email_verifie, password, doit_changer_mot_de_passe, prenom, nom, role, statut_compte,
  filiere_id, annee_entree, annee_sortie, diplome, ville_residence, pays_residence, situation_actuelle, poste_actuel, bio,
  telephone, date_naissance, lien_linkedin, url_photo, date_creation)
select 'd3000000-0000-4000-8000-000000000001', 'ibrahima.faye@demo.ept-alumni.invalid', true,
  coalesce((select password from utilisateur where email = :'compte_modele'), '!'), false,
  'Ibrahima', 'Faye', 'ALUMNI', 'ACTIF', (select id from filiere where nom = 'Génie Informatique et Télécommunications'),
  2013, 2016, 'INGENIEUR', 'Dakar', 'SN', 'EN_POSTE', 'Ingénieur logiciel senior',
  'Ingénieur GIT, promotion 2016. Je construis les services de paiement mobile de Jàmm Pay, après trois ans chez Teranga Télécom. '
  || 'J’accompagne volontiers les élèves sur le choix du stage de fin d’études, la préparation des entretiens techniques et les débuts en entreprise.',
  '+221 77 000 00 01', date '1993-04-17', 'https://www.linkedin.com/in/exemple-demo', '/api/photos/d3000000-0000-4000-8000-0000000000f1.jpg',
  now() - interval '412 days'
on conflict do nothing;

-- Organisme certificateur de la certification AWS (organisme_id est obligatoire sur une formation).
insert into organisme (id, nom, type_organisme, secteur_activite, adresse, pays, statut_validation, etablissement_ept, description, date_creation) values
 ('d3000000-0000-4000-8000-0000000000a1', 'Amazon Web Services', 'ENTREPRISE', 'Informatique en nuage', 'Seattle', 'États-Unis', 'ACTIF', false,
  'Fournisseur de services d’informatique en nuage ; délivre les certifications AWS.', now() - interval '400 days')
on conflict (id) do nothing;

-- Parcours : diplôme, certification, stage de fin d'études, deux postes.
insert into formation (id, utilisateur_id, organisme_id, libelle, type_formation, date_debut, date_fin, est_stage, est_valide, description) values
 ('d3000000-0000-4000-8000-000000000011', 'd3000000-0000-4000-8000-000000000001', (select id from organisme where etablissement_ept limit 1),
  'Diplôme d’ingénieur de conception — Génie Informatique et Télécommunications', 'DIPLOMANTE', date '2013-10-01', date '2016-07-31', false, true,
  'Cycle ingénieur à l’École Polytechnique de Thiès. Projet de fin d’études sur la détection de fraude dans les transactions mobiles.'),
 ('d3000000-0000-4000-8000-000000000012', 'd3000000-0000-4000-8000-000000000001', 'd3000000-0000-4000-8000-0000000000a1',
  'AWS Certified Solutions Architect – Associate', 'CERTIFICATION', date '2022-01-10', date '2022-03-25', false, true,
  'Certification préparée en parallèle de la migration de l’infrastructure de paiement vers le cloud.')
on conflict (id) do nothing;

insert into experience_professionelle (id, utilisateur_id, organisme_id, poste, type_contrat, date_debut, date_fin, est_stage, est_valide, description) values
 ('d3000000-0000-4000-8000-000000000021', 'd3000000-0000-4000-8000-000000000001', (select id from organisme where nom = 'Saloum Analytics'),
  'Stage de fin d’études — Science des données', 'STAGE', date '2016-02-01', date '2016-07-15', true, true,
  'Modèle de détection de transactions suspectes sur six mois d’historique ; tableau de bord de suivi pour l’équipe conformité.'),
 ('d3000000-0000-4000-8000-000000000022', 'd3000000-0000-4000-8000-000000000001', (select id from organisme where nom = 'Teranga Télécom'),
  'Développeur back-end', 'CDI', date '2016-09-01', date '2019-08-31', false, true,
  'API de facturation des forfaits data, passage d’un monolithe PHP à des services Java ; astreinte de production.'),
 ('d3000000-0000-4000-8000-000000000023', 'd3000000-0000-4000-8000-000000000001', (select id from organisme where nom = 'Jàmm Pay'),
  'Ingénieur logiciel senior', 'CDI', date '2019-09-02', null, false, true,
  'Responsable du moteur de paiement marchand (200 000 transactions par jour). Encadre deux ingénieurs et les stagiaires de l’équipe.')
on conflict (id) do nothing;

-- Compétences et langues (le module « profils » complète les autres membres).
insert into competences (id, cle, libelle) values
 ('d3000000-0000-4000-8000-000000000031', 'java', 'Java'),
 ('d3000000-0000-4000-8000-000000000032', 'spring boot', 'Spring Boot'),
 ('d3000000-0000-4000-8000-000000000033', 'postgresql', 'PostgreSQL'),
 ('d3000000-0000-4000-8000-000000000034', 'kubernetes', 'Kubernetes'),
 ('d3000000-0000-4000-8000-000000000035', 'aws', 'AWS'),
 ('d3000000-0000-4000-8000-000000000036', 'securite des paiements', 'Sécurité des paiements')
on conflict (cle) do nothing;
insert into utilisateur_competences (utilisateur_id, competence_id, ordre)
select 'd3000000-0000-4000-8000-000000000001', c.id, v.ordre
from (values ('java', 0), ('spring boot', 1), ('postgresql', 2), ('kubernetes', 3), ('aws', 4), ('securite des paiements', 5)) v(cle, ordre)
join competences c on c.cle = v.cle
on conflict do nothing;
insert into utilisateur_langues (utilisateur_id, code_langue, niveau) values
 ('d3000000-0000-4000-8000-000000000001', 'fr', 'BILINGUE'),
 ('d3000000-0000-4000-8000-000000000001', 'wo', 'MATERNELLE'),
 ('d3000000-0000-4000-8000-000000000001', 'en', 'COURANT')
on conflict do nothing;

commit;
