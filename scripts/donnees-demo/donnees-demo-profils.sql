-- Compétences et langues des membres de démonstration (alumni, étudiants, personnel) qui n'en ont pas encore.
-- Compétences tirées de leur filière, langues réalistes au Sénégal (français, wolof, pulaar, sérère, diola, anglais…).
-- Le tirage dépend de l'identifiant du membre : mêmes résultats à chaque chargement, sur tous les postes.
-- Clés de compétences : même normalisation que le serveur (sans accents, en minuscules).
\set ON_ERROR_STOP on
begin;

create temporary table referentiel (filiere text, cle text, libelle text) on commit drop;
insert into referentiel values
 ('genie informatique et telecommunications', 'python', 'Python'),
 ('genie informatique et telecommunications', 'java', 'Java'),
 ('genie informatique et telecommunications', 'sql', 'SQL'),
 ('genie informatique et telecommunications', 'docker', 'Docker'),
 ('genie informatique et telecommunications', 'react', 'React'),
 ('genie informatique et telecommunications', 'angular', 'Angular'),
 ('genie informatique et telecommunications', 'reseaux', 'Réseaux'),
 ('genie informatique et telecommunications', 'cybersecurite', 'Cybersécurité'),
 ('genie informatique et telecommunications', 'machine learning', 'Machine learning'),
 ('genie informatique et telecommunications', 'linux', 'Linux'),
 ('genie informatique et telecommunications', 'kubernetes', 'Kubernetes'),
 ('genie informatique et telecommunications', '5g', '5G'),
 ('genie civil', 'autocad', 'AutoCAD'),
 ('genie civil', 'beton arme', 'Béton armé'),
 ('genie civil', 'robot structural analysis', 'Robot Structural Analysis'),
 ('genie civil', 'conduite de travaux', 'Conduite de travaux'),
 ('genie civil', 'geotechnique', 'Géotechnique'),
 ('genie civil', 'hydraulique', 'Hydraulique'),
 ('genie civil', 'revit', 'Revit'),
 ('genie civil', 'sig', 'SIG'),
 ('genie electromecanique', 'automatismes', 'Automatismes'),
 ('genie electromecanique', 'maintenance industrielle', 'Maintenance industrielle'),
 ('genie electromecanique', 'solidworks', 'SolidWorks'),
 ('genie electromecanique', 'matlab', 'MATLAB'),
 ('genie electromecanique', 'energie solaire', 'Énergie solaire'),
 ('genie electromecanique', 'electronique embarquee', 'Électronique embarquée'),
 ('genie electromecanique', 'reseaux electriques', 'Réseaux électriques'),
 ('genie electromecanique', 'api siemens', 'API Siemens'),
 ('genie industriel', 'lean', 'Lean'),
 ('genie industriel', 'supply chain', 'Supply chain'),
 ('genie industriel', 'power bi', 'Power BI'),
 ('genie industriel', 'gestion de projet', 'Gestion de projet'),
 ('genie industriel', 'qualite iso 9001', 'Qualité ISO 9001'),
 ('genie industriel', 'recherche operationnelle', 'Recherche opérationnelle'),
 ('genie industriel', 'sap', 'SAP'),
 ('genie aeronautique et aerospatial', 'catia', 'Catia'),
 ('genie aeronautique et aerospatial', 'calcul de structures', 'Calcul de structures'),
 ('genie aeronautique et aerospatial', 'aerodynamique', 'Aérodynamique'),
 ('genie aeronautique et aerospatial', 'nastran', 'Nastran'),
 ('genie aeronautique et aerospatial', 'maintenance aeronautique', 'Maintenance aéronautique'),
 ('genie aeronautique et aerospatial', 'matlab', 'MATLAB'),
 -- Compétences transversales, proposées à tous.
 (null, 'gestion de projet', 'Gestion de projet'),
 (null, 'communication', 'Communication'),
 (null, 'travail en equipe', 'Travail en équipe'),
 (null, 'anglais technique', 'Anglais technique');

insert into competences (id, cle, libelle)
select distinct on (cle) md5('competence/' || cle)::uuid, cle, libelle from referentiel
on conflict (cle) do nothing;

-- Membres à compléter : comptes de démonstration sans aucune compétence.
create temporary table membres on commit drop as
select u.id, u.role, f.cle as filiere from utilisateur u left join filiere f on f.id = u.filiere_id
where u.email like '%@demo.ept-alumni.invalid' and u.role in ('ALUMNI', 'ETUDIANT', 'PERSONNEL')
  and not exists (select 1 from utilisateur_competences uc where uc.utilisateur_id = u.id);

-- 3 à 6 compétences de la filière (2 à 3 pour les étudiants des premières années), plus une transversale sur deux.
insert into utilisateur_competences (utilisateur_id, competence_id, ordre)
select m.id, c.id, (row_number() over (partition by m.id order by r.transversale, hashtext(m.id::text || r.cle)) - 1)::smallint
from membres m
cross join lateral (
  (select r.cle, false as transversale from referentiel r where r.filiere = coalesce(m.filiere, 'genie informatique et telecommunications')
   order by hashtext(m.id::text || r.cle)
   limit case when m.role = 'ETUDIANT' then 2 + abs(hashtext(m.id::text)) % 2 else 3 + abs(hashtext(m.id::text)) % 4 end)
  union all
  (select r.cle, true from referentiel r where r.filiere is null and abs(hashtext(m.id::text || 'transversale')) % 2 = 0
   order by hashtext(m.id::text || r.cle) limit 1)
) r
join competences c on c.cle = r.cle
on conflict do nothing;

-- Langues : français pour tous ; wolof très souvent, langue maternelle régionale parfois, anglais selon le parcours.
insert into utilisateur_langues (utilisateur_id, code_langue, niveau)
select m.id, l.code, l.niveau from membres m
cross join lateral (values
  ('fr', case when abs(hashtext(m.id::text || 'fr')) % 3 = 0 then 'BILINGUE' else 'COURANT' end, true),
  ('wo', case when abs(hashtext(m.id::text || 'wo')) % 5 = 0 then 'COURANT' else 'MATERNELLE' end, abs(hashtext(m.id::text || 'wo')) % 10 < 8),
  ((array['ff', 'srr', 'dyo', 'snk'])[1 + abs(hashtext(m.id::text || 'region')) % 4], 'MATERNELLE', abs(hashtext(m.id::text || 'region')) % 3 = 0),
  ('en', (array['INTERMEDIAIRE', 'COURANT', 'COURANT'])[1 + abs(hashtext(m.id::text || 'en')) % 3], m.role <> 'ETUDIANT' or abs(hashtext(m.id::text || 'en')) % 2 = 0),
  ((array['es', 'ar', 'de', 'pt'])[1 + abs(hashtext(m.id::text || 'autre')) % 4], 'NOTIONS', abs(hashtext(m.id::text || 'autre')) % 4 = 0)
) l(code, niveau, retenue)
where l.retenue
  and not exists (select 1 from utilisateur_langues ul where ul.utilisateur_id = m.id)
on conflict do nothing;

commit;
