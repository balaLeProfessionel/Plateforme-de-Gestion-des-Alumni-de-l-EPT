-- Modération et journal de l'administration :
-- - deux publications problématiques (petite annonce commerciale, fausse information) et leurs signalements,
--   à chaque statut (en attente, publication masquée, signalement rejeté) ;
-- - quelques blocages entre membres (dont le compte principal, qui bloque l'auteur de la petite annonce) ;
-- - le journal des décisions de l'administration (inscriptions, diplomations, classes, chef de département…).
-- Dates calculées par rapport au jour du chargement. Identifiants stables (préfixe d3400000).
\set ON_ERROR_STOP on
begin;

create function pg_temp.u(cle text) returns uuid language sql as
  $$ select id from utilisateur where email = cle || '@demo.ept-alumni.invalid' $$;
create function pg_temp.id(n int) returns uuid language sql as
  $$ select ('d3400000-0000-4000-8000-' || lpad(n::text, 12, '0'))::uuid $$;

-- ---------- Publications signalées ----------
insert into publications (id, auteur_id, type, audience, statut, contenu, publie_le, modifie_le) values
 (pg_temp.id(101), pg_temp.u('bamba.coly'), 'PUBLICATION', 'TOUS', 'PUBLIE',
  'Je vends des clés de licence Windows et Office à 5 000 F, livraison immédiate. Écrivez-moi en privé, paiement par mobile money uniquement.',
  now() - interval '20 hours', now() - interval '20 hours'),
 (pg_temp.id(102), pg_temp.u('mor.dia'), 'PUBLICATION', 'ETUDIANTS', 'MASQUE',
  'C’est officiel : les examens du premier semestre sont repoussés d’un mois pour tout le monde. Partagez !',
  now() - interval '3 days', now() - interval '2 days'),
 (pg_temp.id(103), pg_temp.u('ibrahima.cisse'), 'PUBLICATION', 'TOUS', 'PUBLIE',
  'Je cherche un colocataire à Thiès près de l’école, chambre meublée, disponible dès le mois prochain.',
  now() - interval '30 hours', now() - interval '30 hours')
on conflict (id) do nothing;

insert into signalements_publication (id, publication_id, auteur_id, motif, detail, statut, traite_le, traite_par_id, cree_le, version) values
 (pg_temp.id(201), pg_temp.id(101), pg_temp.u('ibrahima.faye'), 'SPAM', 'Vente de licences douteuses, sans lien avec l’école.', 'EN_ATTENTE', null, null, now() - interval '18 hours', 0),
 (pg_temp.id(202), pg_temp.id(101), pg_temp.u('aida.sene'), 'SPAM', null, 'EN_ATTENTE', null, null, now() - interval '15 hours', 0),
 (pg_temp.id(203), pg_temp.id(101), pg_temp.u('aminata.sarr'), 'CONTENU_INAPPROPRIE', 'Probablement des licences piratées.', 'EN_ATTENTE', null, null, now() - interval '9 hours', 0),
 (pg_temp.id(204), pg_temp.id(102), pg_temp.u('khoudia.seck'), 'FAUSSE_INFORMATION', 'La scolarité n’a rien annoncé de tel.', 'PUBLICATION_MASQUEE',
  now() - interval '2 days', pg_temp.u('admin'), now() - interval '3 days', 1),
 (pg_temp.id(205), pg_temp.id(102), pg_temp.u('elhadji.kane'), 'FAUSSE_INFORMATION', null, 'PUBLICATION_MASQUEE',
  now() - interval '2 days', pg_temp.u('admin'), now() - interval '3 days', 1),
 (pg_temp.id(206), pg_temp.id(103), pg_temp.u('yacine.ndiaye'), 'AUTRE', 'Petite annonce sans lien avec l’école.', 'REJETE',
  now() - interval '1 day', pg_temp.u('admin'), now() - interval '28 hours', 1)
on conflict (id) do nothing;

-- ---------- Blocages ----------
insert into blocages (id, bloqueur_id, bloque_id, cree_le) values
 (pg_temp.id(301), pg_temp.u('ibrahima.faye'), pg_temp.u('bamba.coly'), now() - interval '17 hours'),
 (pg_temp.id(302), pg_temp.u('aida.sene'), pg_temp.u('mor.dia'), now() - interval '2 days'),
 (pg_temp.id(303), pg_temp.u('khoudia.seck'), pg_temp.u('bamba.coly'), now() - interval '12 hours')
on conflict do nothing;

-- ---------- Journal de l'administration ----------
insert into actions_admin (id, admin_id, cible_id, type, details, motif, date_action)
select pg_temp.id(1000 + row_number() over (order by v.quand desc)::int), pg_temp.u('admin'), v.cible, v.type, v.details, v.motif, now() - v.quand
from (values
  (pg_temp.u('ibrahima.faye'), 'VALIDATION_INSCRIPTION', null, null, interval '410 days'),
  (pg_temp.u('ousmane.badji'), 'DESIGNATION_CHEF_DEPARTEMENT', 'Génie Électromécanique', null, interval '200 days'),
  (pg_temp.u('astou.toure'), 'MODIFICATION_CLASSE', 'MASTER1 → MASTER2', null, interval '60 days'),
  (pg_temp.u('aida.sene'), 'MODIFICATION_CLASSE', 'DIC2 → DIC3', null, interval '60 days'),
  (pg_temp.u('penda.drame'), 'MODIFICATION_CLASSE', 'DIC1 → DIC2', null, interval '60 days'),
  (pg_temp.u('aminata.sarr'), 'VALIDATION_INSCRIPTION', null, null, interval '120 days'),
  (pg_temp.u('ousmane.ndiaye'), 'DIPLOMATION', 'Promotion 2016', null, interval '45 days'),
  (pg_temp.u('mor.dia'), 'SUSPENSION', null, 'Publications trompeuses répétées malgré un premier avertissement.', interval '2 days'),
  (pg_temp.u('mor.dia'), 'REACTIVATION', null, 'Engagement écrit de l’étudiant ; dernier avertissement.', interval '1 day'),
  (pg_temp.u('cash-rapide'), 'REFUS_OFFRE_EMPLOI', 'Gagnez 500 000 F par semaine depuis chez vous', 'Offre sans poste réel, qui demande des frais d’inscription.', interval '1 day'),
  (pg_temp.u('garage-mbaye'), 'PUBLICATION_OFFRE_EMPLOI', 'Mécanicien·ne automobile', null, interval '5 hours'),
  (pg_temp.u('claire.dubois'), 'CREATION_COMPTE', 'Visiteur', null, interval '30 days'),
  (pg_temp.u('fatou-binetou.ndiaye'), 'CHANGEMENT_ROLE', 'ALUMNI → PERSONNEL', null, interval '300 days')
) v(cible, type, details, motif, quand)
where v.cible is not null
on conflict (id) do nothing;

commit;
