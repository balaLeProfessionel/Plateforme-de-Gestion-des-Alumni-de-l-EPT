-- Statistiques d'insertion : situations FICTIVES des alumni de démonstration (…@demo.ept-alumni.invalid),
-- à ne jamais charger en production. Chargé après les données étendues ; rejouable : le tirage dépend de
-- l'identifiant du compte, et l'historique de démonstration (source DEMO) est recréé à chaque chargement.
--
-- Les données étendues donnent un poste en cours à chaque alumni : sans déclaration, tous seraient « en poste ».
-- Ce script répartit les situations de façon plausible (promotions récentes plus souvent en recherche ou en
-- études), donne un genre fictif, clôt le poste en cours de ceux qui ne sont plus en poste, varie les diplômes et pose le pays de
-- résidence d'après l'organisme du poste en cours.

begin;

create temporary table tirage_insertion on commit drop as
select u.id,
       u.annee_sortie >= extract(year from current_date)::int - 2 as recente,
       abs(hashtext(u.id::text || ':insertion')) % 100 as situation,
       abs(hashtext(u.id::text || ':diplome')) % 100 as diplome
from utilisateur u
where u.role = 'ALUMNI' and u.email like '%@demo.ept-alumni.invalid';

-- Situation déclarée ; null = non déclarée (déduite du parcours par les statistiques).
alter table tirage_insertion add column choix varchar(20);
update tirage_insertion set choix = case
  when recente and situation < 25 then 'EN_RECHERCHE'
  when recente and situation < 37 then 'EN_ETUDES'
  when recente and situation < 50 then null
  when recente and situation < 55 then 'ENTREPRENEUR'
  when recente then 'EN_POSTE'
  when situation < 8 then 'EN_RECHERCHE'
  when situation < 13 then 'EN_ETUDES'
  when situation < 16 then 'AUTRE'
  when situation < 30 then null
  when situation < 38 then 'ENTREPRENEUR'
  else 'EN_POSTE'
end;

update utilisateur u set situation_actuelle = t.choix from tirage_insertion t where t.id = u.id;

-- Qui n'est plus en poste a quitté son dernier poste il y a quelques mois.
update experience_professionelle e
set date_fin = greatest(e.date_debut + 120, current_date - (60 + t.situation * 3))
from tirage_insertion t
where e.utilisateur_id = t.id and e.date_fin is null and not e.est_stage
  and t.choix in ('EN_RECHERCHE', 'EN_ETUDES', 'AUTRE');

-- Quelques masters et doctorats, pour comparer les diplômes.
update utilisateur u set diplome = case when t.diplome < 12 then 'MASTER' else 'DOCTORAT' end
from tirage_insertion t
where t.id = u.id and t.diplome < 16 and u.diplome = 'INGENIEUR';

-- Pays de résidence d'après l'organisme du poste en cours (codes ISO), sans écraser une valeur saisie.
update utilisateur u set pays_residence = case o.pays
    when 'Sénégal' then 'SN' when 'France' then 'FR' when 'Canada' then 'CA' end
from experience_professionelle e join organisme o on o.id = e.organisme_id
where e.utilisateur_id = u.id and e.date_fin is null and not e.est_stage
  and u.pays_residence is null and u.email like '%@demo.ept-alumni.invalid'
  and o.pays in ('Sénégal', 'France', 'Canada');

-- Historique : la déclaration actuelle, et pour les jeunes diplômés en poste une recherche d'emploi antérieure.
delete from situation_post_diplome s using tirage_insertion t where s.utilisateur_id = t.id;
insert into situation_post_diplome (id, utilisateur_id, situation, declaree_le, source)
select gen_random_uuid(), t.id, t.choix, now() - make_interval(days => t.situation * 3), 'DEMO'
from tirage_insertion t where t.choix is not null;
insert into situation_post_diplome (id, utilisateur_id, situation, declaree_le, source)
select gen_random_uuid(), t.id, 'EN_RECHERCHE', now() - make_interval(days => 300 + t.situation * 3), 'DEMO'
from tirage_insertion t where t.recente and t.choix in ('EN_POSTE', 'ENTREPRENEUR');

-- Genre FICTIF des comptes de démonstration : celui que leur donne le générateur des données étendues
-- (prénom tiré de PRENOMS_F ou PRENOMS_H dans generer-sql-etendu.py). Les autres comptes de démonstration restent
-- sans genre, pour montrer la part « non renseigné ». Aucun compte réel n'est touché.
update utilisateur set genre = 'FEMME'
where email like '%@demo.ept-alumni.invalid' and role <> 'ORGANISME' and prenom in ('Aminata', 'Fatoumata', 'Mariama', 'Khadidiatou', 'Aïssatou', 'Sokhna', 'Adama', 'Dieynaba', 'Astou', 'Coumba', 'Rama', 'Binta', 'Fatou', 'Nafissatou', 'Mame Diarra', 'Maïmouna', 'Oumou', 'Yacine', 'Penda', 'Ramatoulaye', 'Absa', 'Codou', 'Néné', 'Marième', 'Kiné', 'Arame', 'Ndèye Fatou', 'Khoudia');
update utilisateur set genre = 'HOMME'
where email like '%@demo.ept-alumni.invalid' and role <> 'ORGANISME' and prenom in ('Mamadou', 'Abdou', 'Ousseynou', 'Cheikh', 'Ibrahima', 'Malick', 'Thierno', 'Alassane', 'Elhadji', 'Souleymane', 'Djibril', 'Assane', 'Mor', 'Ismaïla', 'Moustapha', 'Omar', 'Boubacar', 'Idrissa', 'Aliou', 'Demba', 'Samba', 'Massamba', 'Mbaye', 'Khadim', 'Youssou', 'Fallou', 'Matar', 'Bamba', 'Ndiaga', 'Seydou');

-- Nationalité FICTIVE des comptes de démonstration, tirée de façon stable à partir de l'identifiant : environ 80 % de
-- Sénégalais, le reste réparti entre quinze pays d'Afrique, et environ 3 % laissés vides pour montrer la part
-- « non renseignée ». Aucun compte réel n'est touché.
update utilisateur u set nationalite = case
    when t.tirage < 3 then null
    when t.tirage < 81 then 'SN'
    else (array['ML', 'GN', 'BF', 'NE', 'BJ', 'TG', 'CI', 'CM', 'MR', 'GA', 'TD', 'CG', 'KM', 'GM', 'DJ'])[1 + (t.tirage - 81) % 15]
  end
from (select id, abs(hashtext(id::text || ':nationalite')) % 100 as tirage from utilisateur
      where email like '%@demo.ept-alumni.invalid' and role <> 'ORGANISME') t
where t.id = u.id;

commit;
