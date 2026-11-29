-- Compléments : tables que les autres modules laissaient vides.
--  · pièces jointes des offres de stage (fiches de poste, PDF générés par charger.sh) ;
--  · historique des imports de CV par l'IA (terminés : le brouillon extrait n'est jamais conservé) ;
--  · ciblage par filière d'une campagne d'enquête encore programmée.
-- Identifiants stables préfixés d3500000. Rejouable.
\set ON_ERROR_STOP on

-- 1. Fiches de poste jointes aux offres de stage (dossier documents/offres de l'API).
insert into piece_jointe_offre (id, offre_id, nom_fichier, nom_stocke, taille, ajoutee_le)
select v.id::uuid, v.offre::uuid, v.nom, v.id || '.pdf', v.taille, o.creee_le + interval '2 hours'
from (values
  ('d3500000-0000-4000-8000-000000000001', 'd0000000-0000-4000-8000-000000000001', 'Fiche de poste - Analyse des données clients.pdf', 184320),
  ('d3500000-0000-4000-8000-000000000002', 'd0000000-0000-4000-8000-000000000001', 'Présentation de l’équipe Data.pdf', 1258291),
  ('d3500000-0000-4000-8000-000000000003', 'd0000000-0000-4000-8000-000000000002', 'Fiche alternance - Supervision réseau.pdf', 221184),
  ('d3500000-0000-4000-8000-000000000004', 'd0000000-0000-4000-8000-000000000004', 'Cahier des charges - Centrale hybride.pdf', 942080),
  ('d3500000-0000-4000-8000-000000000005', 'd0000000-0000-4000-8000-000000000005', 'Fiche de poste - Développeur stagiaire.pdf', 163840),
  ('d3500000-0000-4000-8000-000000000006', 'd0000000-0000-4000-8000-000000000006', 'Note de cadrage - Irrigation connectée.pdf', 389120)
) v(id, offre, nom, taille)
join offre_stage o on o.id = v.offre::uuid
on conflict (id) do nothing;

-- 2. Imports de CV : surtout validés (le membre a relu puis enregistré son profil), quelques abandons et échecs.
--    Membres choisis de façon stable (hachage de l'identifiant), alumni et élèves actifs.
with membres as (
  select u.id, u.date_creation, row_number() over (order by md5(u.id::text)) as n
  from utilisateur u
  where u.role in ('ALUMNI', 'ETUDIANT') and u.statut_compte = 'ACTIF'
    and u.id <> 'd3000000-0000-4000-8000-000000000001'
),
imports(n, statut, source, fichiers, jours, entree, sortie, message) as (values
  (1, 'VALIDE', 'TEXTE', 1, 210, 4120, 1380, null),
  (2, 'VALIDE', 'TEXTE', 1, 176, 3650, 1210, null),
  (3, 'VALIDE', 'IMAGES', 2, 151, 6890, 1490, null),
  (4, 'VALIDE', 'TEXTE', 1, 133, 5210, 1720, null),
  (5, 'ABANDONNE', 'TEXTE', 1, 120, 2980, 940, null),
  (6, 'VALIDE', 'TEXTE', 1, 97, 4470, 1530, null),
  (7, 'ECHEC', 'IMAGES', 1, 88, 3120, 60, 'Aucune information de parcours n''a été trouvée dans ce document. Vérifiez qu''il s''agit bien de votre CV.'),
  (8, 'VALIDE', 'IMAGES', 3, 74, 9340, 1660, null),
  (9, 'VALIDE', 'TEXTE', 1, 61, 3890, 1290, null),
  (10, 'ABANDONNE', 'IMAGES', 1, 45, 5020, 1110, null),
  (11, 'VALIDE', 'TEXTE', 1, 32, 4760, 1600, null),
  (12, 'ECHEC', 'TEXTE', 1, 19, null, null, 'L''analyse de votre CV n''a pas abouti.'),
  (13, 'VALIDE', 'TEXTE', 1, 9, 4310, 1470, null),
  (14, 'VALIDE', 'IMAGES', 2, 3, 7150, 1540, null)
)
insert into imports_cv (id, utilisateur_id, statut, type_source, nombre_fichiers, fournisseur, modele, resultat, message_erreur,
                        jetons_entree, jetons_sortie, consentement_le, cree_le, termine_le, expire_le)
select ('d3500000-0000-4000-8000-0000000001' || lpad(i.n::text, 2, '0'))::uuid, m.id, i.statut, i.source, i.fichiers,
  case when i.entree is null then null else 'anthropic' end,
  case when i.entree is null then null else 'claude-opus-5-5' end,
  null, i.message, i.entree, i.sortie,
  now() - make_interval(days => i.jours), now() - make_interval(days => i.jours),
  now() - make_interval(days => i.jours) + make_interval(secs => 20 + i.n * 3), null
from imports i join membres m on m.n = i.n
on conflict (id) do nothing;

-- Le compte principal a importé son CV avant de compléter son profil.
insert into imports_cv (id, utilisateur_id, statut, type_source, nombre_fichiers, fournisseur, modele, resultat, message_erreur,
                        jetons_entree, jetons_sortie, consentement_le, cree_le, termine_le, expire_le)
values ('d3500000-0000-4000-8000-000000000200', 'd3000000-0000-4000-8000-000000000001', 'VALIDE', 'TEXTE', 1, 'anthropic',
  'claude-opus-5-5', null, null, 5480, 1820, now() - interval '400 days', now() - interval '400 days',
  now() - interval '400 days' + interval '31 seconds', null)
on conflict (id) do nothing;

-- 3. Ciblage par filière : la campagne « Besoins en formation continue » (programmée, aucune invitation encore
--    envoyée) vise les diplômés des filières informatique, électromécanique et industrielle.
insert into campagne_enquete_filiere (campagne_id, filiere_id)
select 'de540000-0000-4000-8000-000000000003', f.id
from filiere f
where f.nom in ('Génie Informatique et Télécommunications', 'Génie Électromécanique', 'Génie Industriel')
  and not exists (select 1 from invitations_enquete i where i.campagne_id = 'de540000-0000-4000-8000-000000000003')
  and not exists (select 1 from campagne_enquete_filiere c where c.campagne_id = 'de540000-0000-4000-8000-000000000003' and c.filiere_id = f.id);
