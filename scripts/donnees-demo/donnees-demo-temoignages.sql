-- Témoignages de démonstration (base de développement uniquement) : personnes et propos fictifs.
-- À charger APRÈS donnees-demo.sql et donnees-demo-etendues.sql, qui créent les membres et leurs portraits.
-- La table est créée par le backend au démarrage. Identifiants stables : le script peut être rejoué.
\set ON_ERROR_STOP on
begin;

insert into temoignages (id, nom, promotion, fonction, organisation, pays, texte, url_photo, publie, ordre, cree_le)
select v.id::uuid, v.nom, v.promotion, v.fonction, v.organisation, v.pays, v.texte, u.url_photo, true, v.ordre, now()
from (values
  ('3c1a7f10-52d4-5c0e-9a11-7d2e4b6f0a01', 'aminata.sarr@demo.ept-alumni.invalid', 'Aminata Sarr', 'D2012', 'Directrice technique', 'Saloum Analytics', 'Sénégal', 1,
   'Douze ans après la sortie, on s’était perdus de vue avec la moitié de la promo. J’ai tapé « D2012 » dans l’annuaire un soir, et le lendemain notre groupe comptait trente personnes. Depuis, je suis deux étudiantes de GIT en mentorat : un appel par mois, et beaucoup de messages entre deux.'),
  ('3c1a7f10-52d4-5c0e-9a11-7d2e4b6f0a02', 'moussa.diop@demo.ept-alumni.invalid', 'Moussa Diop', 'D2011', 'Responsable maintenance industrielle', 'Baobab Énergie', 'Sénégal', 2,
   'Une élève de génie électromécanique m’a écrit pour son projet de fin d’études sur la maintenance des groupes électrogènes. C’est exactement mon quotidien. Trois séances ont suffi pour cadrer son sujet, et elle a fait son stage chez nous.'),
  ('3c1a7f10-52d4-5c0e-9a11-7d2e4b6f0a03', 'lamine.toure@demo.ept-alumni.invalid', 'Lamine Touré', 'D2009', 'Directeur régional des travaux', 'Thiès Ingénierie Conseil', 'Sénégal', 3,
   'Quinze ans sur les chantiers, et je n’étais jamais revenu à Thiès. J’ai vu passer l’annonce du Weekend de l’ancien sur la plateforme et j’ai pris la route. Retrouver la photo de ma promotion exposée sur la place, en uniforme, ça m’a fait quelque chose. Cette année, je reviens parler béton aux élèves de génie civil.'),
  ('3c1a7f10-52d4-5c0e-9a11-7d2e4b6f0a04', 'assane.gueye@demo.ept-alumni.invalid', 'Assane Gueye', 'D2004', 'Directeur de projets', 'Dakar Cloud Services', 'Sénégal', 4,
   'On cherchait un ingénieur réseaux, vite. Plutôt qu’une annonce, j’ai filtré l’annuaire sur la filière télécoms et les cinq dernières promotions. Les profils sont vérifiés par l’école, on sait à qui on parle. Il a été recruté en trois semaines.'),
  ('3c1a7f10-52d4-5c0e-9a11-7d2e4b6f0a05', 'souleymane.mbengue@demo.ept-alumni.invalid', 'Souleymane Mbengue', 'D2009', 'Directeur de projets', 'Ciments de la Petite Côte', 'Sénégal', 5,
   'Les étudiants me posent des questions très concrètes : quel premier poste viser, faut-il un master après l’EPT, comment se passe la vie en cimenterie. Je réponds quand je peux, entre deux réunions. C’est peu de chose pour moi, et j’aurais aimé avoir ça à leur âge.')
) as v(id, email, nom, promotion, fonction, organisation, pays, ordre, texte)
join utilisateur u on u.email = v.email
on conflict (id) do update set
  nom = excluded.nom, promotion = excluded.promotion, fonction = excluded.fonction, organisation = excluded.organisation,
  pays = excluded.pays, texte = excluded.texte, url_photo = excluded.url_photo, publie = excluded.publie, ordre = excluded.ordre;

commit;
