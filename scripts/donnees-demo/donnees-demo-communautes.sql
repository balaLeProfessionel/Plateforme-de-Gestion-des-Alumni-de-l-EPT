-- Communautés de promo de la messagerie, chargées avant donnees-demo-messagerie.sql.
-- L'application crée elle-même les communautés automatiques (promo, filière, promo × filière) au démarrage et à
-- chaque changement de profil. Dans la pile de démonstration, les membres sont insérés après le démarrage de
-- l'API : on crée ici les communautés de promo (mêmes clé, nom et description que CommunauteService) pour que les
-- discussions de promo de la messagerie aient où s'écrire. demo.ps1 redémarre ensuite l'API, qui complète les
-- membres et crée les communautés de filière. Dans la pile de développement, elles existent déjà : rien n'est fait.
\set ON_ERROR_STOP on

insert into conversations (id, type, categorie, acces, cle_communaute, nom, description, cree_le, dernier_message_le)
select md5('communaute/PROMO:' || p.annee)::uuid, 'GROUPE', 'PROMO', 'OUVERTE', 'PROMO:' || p.annee, 'Promo ' || p.annee,
  'Tous les membres EPT de la promo ' || p.annee || '.', now() - interval '400 days', now() - interval '400 days'
from (select distinct annee_sortie as annee from utilisateur
      where annee_sortie is not null and role in ('ALUMNI', 'ETUDIANT')) p
on conflict (cle_communaute) do nothing;
