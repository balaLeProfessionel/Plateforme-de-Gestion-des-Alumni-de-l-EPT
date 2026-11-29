-- Organismes dont le module Offres d'emploi a besoin en plus des données de base (préfixe d3100000) :
-- Sahel Numérique (validé) et six organismes inscrits que l'école n'a pas encore validés. Ces derniers
-- soumettent des offres : la file de vérification de l'administration dépasse une page.
-- Le mot de passe est recopié du compte modèle ; la pile de démonstration le remplace ensuite.
\set ON_ERROR_STOP on
begin;

insert into organisme (id, nom, type_organisme, secteur_activite, adresse, pays, statut_validation, etablissement_ept, description, date_creation) values
 ('d3100000-0000-4000-8000-000000000001', 'Sahel Numérique', 'ENTREPRISE', 'Services numériques aux collectivités', 'Saint-Louis, Sor', 'Sénégal', 'ACTIF', false,
  'Sahel Numérique conçoit des applications pour les collectivités du nord du pays : état civil, collecte des taxes, signalements citoyens.', now() - interval '300 days'),
 ('d3100000-0000-4000-8000-000000000002', 'Cabinet Ndiaye Comptabilité', 'ENTREPRISE', 'Expertise comptable', 'Dakar, Point E', 'Sénégal', 'EN_ATTENTE', false,
  'Cabinet d’expertise comptable pour les PME de Dakar.', now() - interval '9 days'),
 ('d3100000-0000-4000-8000-000000000003', 'Garage Mbaye et Fils', 'ENTREPRISE', 'Mécanique automobile', 'Pikine, route des Niayes', 'Sénégal', 'EN_ATTENTE', false,
  'Garage familial, entretien et réparation de véhicules légers et utilitaires.', now() - interval '8 days'),
 ('d3100000-0000-4000-8000-000000000004', 'Groupe scolaire Les Pédagogues', 'ETABLISSEMENT_ENSEIGNEMENT', 'Enseignement privé', 'Dakar, Parcelles Assainies', 'Sénégal', 'EN_ATTENTE', false,
  'Établissement privé du primaire au lycée.', now() - interval '6 days'),
 ('d3100000-0000-4000-8000-000000000005', 'Kaolack Distribution', 'ENTREPRISE', 'Distribution de produits alimentaires', 'Kaolack, Médina', 'Sénégal', 'EN_ATTENTE', false,
  'Grossiste en produits alimentaires pour le centre du pays.', now() - interval '5 days'),
 ('d3100000-0000-4000-8000-000000000006', 'Studio Digital Teranga', 'ENTREPRISE', 'Agence de communication', 'Dakar, Mermoz', 'Sénégal', 'EN_ATTENTE', false,
  'Agence de communication digitale et de création de sites.', now() - interval '3 days'),
 ('d3100000-0000-4000-8000-000000000007', 'Cash Rapide Afrique', 'AUTRE', null, null, null, 'EN_ATTENTE', false,
  null, now() - interval '2 days')
on conflict (id) do nothing;

insert into utilisateur (id, email, email_verifie, password, doit_changer_mot_de_passe, nom, role, statut_compte, organisme_id, date_creation)
select v.id::uuid, v.email, true, coalesce((select password from utilisateur where email = :'compte_modele'), '!'), false,
  o.nom, 'ORGANISME', case when o.statut_validation = 'ACTIF' then 'ACTIF' else 'EN_ATTENTE' end, o.id, o.date_creation
from (values
  ('d3100000-0000-4000-8000-000000000101', 'sahel-numerique@demo.ept-alumni.invalid', 'd3100000-0000-4000-8000-000000000001'),
  ('d3100000-0000-4000-8000-000000000102', 'cabinet-ndiaye@demo.ept-alumni.invalid', 'd3100000-0000-4000-8000-000000000002'),
  ('d3100000-0000-4000-8000-000000000103', 'garage-mbaye@demo.ept-alumni.invalid', 'd3100000-0000-4000-8000-000000000003'),
  ('d3100000-0000-4000-8000-000000000104', 'les-pedagogues@demo.ept-alumni.invalid', 'd3100000-0000-4000-8000-000000000004'),
  ('d3100000-0000-4000-8000-000000000105', 'kaolack-distribution@demo.ept-alumni.invalid', 'd3100000-0000-4000-8000-000000000005'),
  ('d3100000-0000-4000-8000-000000000106', 'studio-teranga@demo.ept-alumni.invalid', 'd3100000-0000-4000-8000-000000000006'),
  ('d3100000-0000-4000-8000-000000000107', 'cash-rapide@demo.ept-alumni.invalid', 'd3100000-0000-4000-8000-000000000007')
) v(id, email, organisme)
join organisme o on o.id = v.organisme::uuid
on conflict do nothing;

commit;
