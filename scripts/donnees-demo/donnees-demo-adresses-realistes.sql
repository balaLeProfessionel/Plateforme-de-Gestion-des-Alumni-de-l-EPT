-- Adresses e-mail réalistes pour la pile de démonstration (dernière étape de demo/chargeur/charger.sh).
-- Les scripts de données retrouvent les membres par leur adresse interne « …@demo.ept-alumni.invalid » : cette étape
-- vient donc après tous les modules. Elle n'est PAS jouée sur la pile de développement.
--   - élèves : adresse de l'école (prenom.nom@ept.edu.sn) ;
--   - personnel et administration : adresse officielle (ept.sn ou ept.edu.sn) ;
--   - alumni et visiteurs : adresse personnelle (Gmail, Yahoo, Hotmail, Outlook, Orange…), formes variées ;
--   - organismes : adresse de contact ou de recrutement sur leur domaine ; les petites structures en attente de
--     validation utilisent une messagerie gratuite, comme dans la réalité.
-- L'application n'envoie aucun e-mail (EmailService écrit dans les journaux) : ces adresses ne reçoivent rien.
-- Tirage stable (selon l'identifiant) : mêmes adresses sur tous les postes.
\set ON_ERROR_STOP on
create extension if not exists unaccent;
begin;

-- « Mame Diarra » → « mamediarra » (sep = '') ou « mame.diarra » (sep = '.').
create function pg_temp.slug(t text, sep text) returns text language sql immutable as $$
  select trim(both sep from regexp_replace(lower(unaccent(coalesce(t, ''))), '[^a-z0-9]+', sep, 'g')) $$;
create function pg_temp.h(id uuid, sel text) returns int language sql immutable as $$ select abs(hashtext(id::text || sel)) $$;

-- Comptes cités dans demo/README.md et demo.ps1 : adresses fixées à la main.
create temporary table adresses_fixes (interne text, adresse text) on commit drop;
insert into adresses_fixes values
 ('ibrahima.faye', 'ibrahima.faye93@gmail.com'),
 ('admin', 'mamediarra.ndour@ept.sn'),
 ('aida.sene', 'aida.sene@ept.edu.sn'),
 ('ousmane.badji', 'obadji@ept.sn'),
 ('claire.dubois', 'claire.dubois@orange.fr'),
 -- Organismes : domaine propre, ou messagerie gratuite pour les petites structures.
 ('agence-infra-thies', 'courrier@ait.gouv.sn'),
 ('aero-atlantique', 'recrutement@atlantique-aero.com'),
 ('atlantique-logistique', 'rh@alp-dakar.sn'),
 ('aerotech-ingenierie', 'recrutement@aerotech-ingenierie.fr'),
 ('baobab-energie', 'rh@baobab-energie.sn'),
 ('cap-vert-construction', 'recrutement@capvert-construction.sn'),
 ('ciments-petite-cote', 'rh@cpc-ciments.sn'),
 ('dakar-cloud', 'recrutement@dakarcloud.sn'),
 ('hydraulique-rurale', 'drh.kedougou@hydraulique.gouv.sn'),
 ('eau-vive-sahel', 'contact@eauvivesahel.org'),
 ('genie-nord', 'contact@genienord.sn'),
 ('ingenieurs-solidaires', 'contact@ingenieurs-solidaires.org'),
 ('institut-paris', 'relations.internationales@iesp-paris.fr'),
 ('jamm-pay', 'talents@jammpay.sn'),
 ('kerdata', 'jobs@saloumanalytics.sn'),
 ('lumen-conseil', 'contact@lumen-conseil.sn'),
 ('mines-orientales', 'rh@mso-mines.sn'),
 ('sahel-agritech', 'hello@sahelagritech.com'),
 ('sahel-energie', 'recrutement@sed-energie.sn'),
 ('teranga-telecom', 'carrieres@terangatelecom.sn'),
 ('tic-conseil', 'contact@tic-conseil.sn'),
 ('universite-atlantique', 'cooperation@univ-littoral-atlantique.sn'),
 ('sahel-numerique', 'contact@sahelnumerique.sn'),
 ('cabinet-ndiaye', 'cabinet.ndiaye.compta@gmail.com'),
 ('garage-mbaye', 'garagembayeetfils@gmail.com'),
 ('les-pedagogues', 'gs.lespedagogues@yahoo.fr'),
 ('kaolack-distribution', 'kaolackdistribution@gmail.com'),
 ('studio-teranga', 'hello@studioteranga.com'),
 ('cash-rapide', 'cashrapide.afrique@gmail.com');

create temporary table candidates on commit drop as
select u.id,
  coalesce(f.adresse, case
    -- Élèves : toujours l'adresse de l'école.
    when u.role = 'ETUDIANT' then pg_temp.slug(u.prenom, '.') || '.' || pg_temp.slug(u.nom, '.') || '@ept.edu.sn'
    -- Personnel et administration : initiale + nom, ou prénom.nom.
    when u.role in ('PERSONNEL', 'ADMIN') then case when pg_temp.h(u.id, 'p') % 2 = 0
      then left(pg_temp.slug(u.prenom, ''), 1) || pg_temp.slug(u.nom, '') || '@ept.sn'
      else pg_temp.slug(u.prenom, '.') || '.' || pg_temp.slug(u.nom, '.') || '@ept.edu.sn' end
    -- Organismes sans adresse fixée : contact@<nom>.sn.
    when u.role = 'ORGANISME' then 'contact@' || pg_temp.slug(coalesce(o.nom, u.nom), '-') || '.sn'
    -- Alumni et visiteurs : adresse personnelle aux formes variées.
    else (case pg_temp.h(u.id, 'forme') % 6
        when 0 then pg_temp.slug(u.prenom, '.') || '.' || pg_temp.slug(u.nom, '.')
        when 1 then pg_temp.slug(u.prenom, '') || pg_temp.slug(u.nom, '')
          -- Année de naissance probable (sortie de l'école vers 23 ans) : « moussadiop93 ».
          || coalesce(lpad(((u.annee_sortie - 23) % 100)::text, 2, '0'), (80 + pg_temp.h(u.id, 'an') % 20)::text)
        when 2 then left(pg_temp.slug(u.prenom, ''), 1) || pg_temp.slug(u.nom, '')
        when 3 then pg_temp.slug(u.nom, '') || '.' || pg_temp.slug(u.prenom, '.')
        when 4 then pg_temp.slug(u.prenom, '') || '_' || pg_temp.slug(u.nom, '')
        else pg_temp.slug(u.prenom, '.') || pg_temp.slug(u.nom, '') || (pg_temp.h(u.id, 'n') % 90 + 10)::text
      end) || '@' || (array['gmail.com', 'gmail.com', 'gmail.com', 'gmail.com', 'yahoo.fr', 'yahoo.fr', 'hotmail.fr',
                            'outlook.com', 'orange.sn', 'hotmail.com'])[1 + pg_temp.h(u.id, 'domaine') % 10]
  end) as adresse
from utilisateur u
left join organisme o on o.id = u.organisme_id
left join adresses_fixes f on f.interne || '@demo.ept-alumni.invalid' = u.email
where u.email like '%@demo.ept-alumni.invalid';

-- Homonymes : la deuxième « aminata.sarr@gmail.com » devient « aminata.sarr2@gmail.com ».
update utilisateur u set email = c.adresse_finale
from (
  select id, case when rang = 1 then adresse
    else split_part(adresse, '@', 1) || rang || '@' || split_part(adresse, '@', 2) end as adresse_finale
  from (select id, adresse, row_number() over (partition by adresse order by id) as rang from candidates) r
) c
where u.id = c.id;

-- Autres adresses affichées par l'application, hors comptes :
-- destinataires des sollicitations de stage (adresse du compte de l'organisme, désormais réaliste) ;
update sollicitation_destinataire d set email = u.email
from (select distinct on (organisme_id) organisme_id, email from utilisateur where organisme_id is not null
      order by organisme_id, date_creation) u
where u.organisme_id = d.organisme_id and d.email like '%.invalid';
-- adresse de contact des fiches d'organisme : celle de leur compte ;
update organisme o set email = u.email
from (select distinct on (organisme_id) organisme_id, email from utilisateur where organisme_id is not null
      order by organisme_id, date_creation) u
where u.organisme_id = o.id and (o.email is null or o.email like '%.invalid');
-- tuteurs de stage : « awa.ndiaye@saloumanalytics.example.invalid » devient « awa.ndiaye@saloumanalytics.sn » ;
update stage set tuteur_email = replace(tuteur_email, '.example.invalid', '.sn') where tuteur_email like '%.example.invalid';
-- étudiants entrants des établissements partenaires : adresse étudiante du domaine de leur établissement
-- (« etu.iesp-paris.fr »), ou tirée de son nom s'il n'a pas de compte.
update mobilite m set email = split_part(m.email, '@', 1) || '@etu.' || coalesce(
    (select split_part(u.email, '@', 2) from utilisateur u where u.organisme_id = o.id and u.email not like '%@gmail.com'
     order by u.date_creation limit 1),
    pg_temp.slug(o.nom, '-') || case o.pays when 'France' then '.fr' when 'Canada' then '.ca' else '.sn' end)
from organisme o
where o.id = m.organisme_id and m.email like '%.invalid';

commit;
