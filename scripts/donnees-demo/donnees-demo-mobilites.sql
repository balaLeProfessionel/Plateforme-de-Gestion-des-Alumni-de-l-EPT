-- Module mobilités : offres des établissements partenaires dans tous les statuts, candidatures (envoyées, retirées,
-- retenues, liste d'attente, non retenues, désistement), mobilités sortantes et entrantes à chaque étape, historique
-- et pièces PDF (créées par charger.sh d'après les tables piece_*).
-- Dates et années universitaires calculées par rapport au jour du chargement. Identifiants stables (préfixe d3200000).
-- Pour modifier : éditer ce fichier puis relancer demo/demo.ps1 (ou charger.sh).
\set ON_ERROR_STOP on
begin;

create function pg_temp.u(cle text) returns uuid language sql as
  $$ select id from utilisateur where email = cle || '@demo.ept-alumni.invalid' $$;
create function pg_temp.org(n text) returns uuid language sql as $$ select id from organisme where nom = n $$;
create function pg_temp.fil(c text) returns uuid language sql as $$ select id from filiere where cle = c $$;
-- Année universitaire (octobre → septembre) décalée de d années : « 2026-2027 » en novembre 2026 pour d = 0.
create function pg_temp.annee(d int) returns text language sql as $$
  select (extract(year from current_date - interval '9 months')::int + d) || '-' || (extract(year from current_date - interval '9 months')::int + d + 1) $$;
-- Identifiant stable du module : pg_temp.id(42) = d3200000-0000-4000-8000-000000000042.
create function pg_temp.id(n int) returns uuid language sql as
  $$ select ('d3200000-0000-4000-8000-' || lpad(n::text, 12, '0'))::uuid $$;

-- Établissement partenaire supplémentaire (au Canada), sans compte : ses offres sont saisies par l'école.
insert into organisme (id, nom, type_organisme, secteur_activite, adresse, pays, statut_validation, etablissement_ept, description, date_creation)
values (pg_temp.id(1), 'Université du Québec à Trois-Rives', 'ETABLISSEMENT_ENSEIGNEMENT', 'Enseignement supérieur et recherche',
  'Trois-Rives, Québec', 'Canada', 'ACTIF', false,
  'Université partenaire de l’EPT pour les échanges en génie informatique et les séjours de recherche.', now() - interval '700 days')
on conflict (id) do nothing;

-- ---------- Offres ----------
insert into offre_mobilite (id, titre, description, organisme_id, creee_par_id, type_mobilite, periode, duree_semaines, public_vise,
  annee_universitaire, pays, ville, nombre_places, date_limite, statut, publiee_le, liste_publiee_le, motif_retrait, creee_le, version) values
 (pg_temp.id(101), 'Semestre d’échange en génie informatique',
  'Un semestre au département de génie informatique : cours de systèmes distribués, d’apprentissage automatique et de génie logiciel, '
  || 'avec un projet intégrateur en équipe mixte. Crédits reconnus par l’EPT. Logement en résidence universitaire réservé aux étudiants d’échange.',
  pg_temp.org('Université du Québec à Trois-Rives'), pg_temp.u('admin'), 'ECHANGE', 'SEMESTRE_2', null, 'ETUDIANTS',
  pg_temp.annee(0), 'Canada', 'Trois-Rives', 2, current_date + 18, 'PUBLIEE', now() - interval '12 days', null, null, now() - interval '12 days', 0),
 (pg_temp.id(102), 'Double diplôme ingénieur — Énergie et systèmes électriques',
  'Deux années à Paris, la seconde validée par les deux écoles : à la sortie, le diplôme d’ingénieur de l’EPT et le diplôme de l’Institut. '
  || 'Stage de fin d’études en France. Bourse d’excellence possible pour les deux premiers classés.',
  pg_temp.org('Institut d’études supérieures de Paris'), pg_temp.u('institut-paris'), 'DOUBLE_DIPLOME', 'ANNEE', null, 'ETUDIANTS',
  pg_temp.annee(1), 'France', 'Paris', 2, current_date - 25, 'LISTE_PUBLIEE', now() - interval '70 days', now() - interval '6 days', null, now() - interval '70 days', 0),
 (pg_temp.id(103), 'Séjour d’enseignement et de recherche — Hydraulique côtière',
  'Quatre semaines au laboratoire d’hydraulique côtière : un module de cours pour les masters et un travail commun sur l’érosion du littoral.',
  pg_temp.org('Université du littoral Atlantique'), pg_temp.u('universite-atlantique'), 'ENSEIGNEMENT_RECHERCHE', 'SEJOUR', 4, 'ENSEIGNANTS',
  pg_temp.annee(0), 'Sénégal', 'Saint-Louis', 2, current_date + 30, 'PUBLIEE', now() - interval '5 days', null, null, now() - interval '5 days', 0),
 (pg_temp.id(104), 'Semestre d’échange en génie civil',
  'Semestre d’automne : structures, géotechnique et projet de construction durable. Les candidatures ont été closes plus tôt : '
  || 'le nombre de dossiers dépasse largement les places.',
  pg_temp.org('Institut d’études supérieures de Paris'), pg_temp.u('institut-paris'), 'ECHANGE', 'SEMESTRE_1', null, 'ETUDIANTS',
  pg_temp.annee(1), 'France', 'Paris', 1, current_date + 6, 'CLOTUREE', now() - interval '30 days', null, null, now() - interval '30 days', 0),
 (pg_temp.id(105), 'École d’été en intelligence artificielle',
  'Trois semaines de cours intensifs et d’ateliers pratiques.',
  pg_temp.org('Université du Québec à Trois-Rives'), pg_temp.u('admin'), 'ECHANGE', 'SEJOUR', 3, 'ETUDIANTS',
  pg_temp.annee(0), 'Canada', 'Trois-Rives', 4, current_date + 40, 'RETIREE', now() - interval '20 days', null,
  'Programme suspendu par l’université partenaire pour cette année : une nouvelle offre sera publiée l’an prochain.', now() - interval '20 days', 0),
 (pg_temp.id(106), 'Semestre d’échange en génie informatique',
  'Offre de l’an dernier : un semestre de spécialisation en science des données.',
  pg_temp.org('Université du littoral Atlantique'), pg_temp.u('universite-atlantique'), 'ECHANGE', 'SEMESTRE_2', null, 'ETUDIANTS',
  pg_temp.annee(-1), 'Sénégal', 'Saint-Louis', 1, current_date - 300, 'LISTE_PUBLIEE', now() - interval '360 days', now() - interval '290 days', null, now() - interval '360 days', 0)
on conflict (id) do nothing;

insert into offre_mobilite_filiere (offre_id, filiere_id) values
 (pg_temp.id(101), pg_temp.fil('genie informatique et telecommunications')),
 (pg_temp.id(102), pg_temp.fil('genie electromecanique')),
 (pg_temp.id(104), pg_temp.fil('genie civil')),
 (pg_temp.id(106), pg_temp.fil('genie informatique et telecommunications'))
on conflict do nothing;
insert into offre_mobilite_classe (offre_id, classe) values
 (pg_temp.id(101), 'DIC2'), (pg_temp.id(101), 'DIC3'), (pg_temp.id(102), 'DIC2'), (pg_temp.id(102), 'DIC3'),
 (pg_temp.id(104), 'DIC2'), (pg_temp.id(104), 'DIC3'), (pg_temp.id(105), 'DIC1'), (pg_temp.id(105), 'DIC2'),
 (pg_temp.id(106), 'MASTER1')
on conflict do nothing;
insert into offre_mobilite_piece_demandee (offre_id, type_piece) values
 (pg_temp.id(101), 'LETTRE_MOTIVATION'), (pg_temp.id(101), 'RELEVES_NOTES'), (pg_temp.id(101), 'CERTIFICAT_LANGUE'),
 (pg_temp.id(102), 'LETTRE_MOTIVATION'), (pg_temp.id(102), 'RELEVES_NOTES'), (pg_temp.id(102), 'CV'),
 (pg_temp.id(103), 'CV'), (pg_temp.id(104), 'LETTRE_MOTIVATION'), (pg_temp.id(104), 'RELEVES_NOTES'),
 (pg_temp.id(106), 'RELEVES_NOTES')
on conflict do nothing;
insert into piece_jointe_offre_mobilite (id, offre_id, nom_fichier, nom_stocke, taille, ajoutee_le) values
 (pg_temp.id(151), pg_temp.id(101), 'Guide de l’étudiant d’échange.pdf', pg_temp.id(151) || '.pdf', 612, now() - interval '12 days'),
 (pg_temp.id(152), pg_temp.id(102), 'Règlement du double diplôme.pdf', pg_temp.id(152) || '.pdf', 612, now() - interval '70 days'),
 (pg_temp.id(153), pg_temp.id(103), 'Programme du séjour.pdf', pg_temp.id(153) || '.pdf', 612, now() - interval '5 days')
on conflict (id) do nothing;

-- ---------- Candidatures ----------
insert into candidature_mobilite (id, offre_id, candidat_id, statut, soumise_le, retiree_le, decidee_le, decidee_par_id, rang_attente, version) values
 -- Échange au Canada : dossiers envoyés, l'un retiré.
 (pg_temp.id(201), pg_temp.id(101), pg_temp.u('khoudia.seck'), 'SOUMISE', now() - interval '9 days', null, null, null, null, 0),
 (pg_temp.id(202), pg_temp.id(101), pg_temp.u('elhadji.kane'), 'SOUMISE', now() - interval '6 days', null, null, null, null, 0),
 (pg_temp.id(203), pg_temp.id(101), pg_temp.u('yacine.diouf'), 'SOUMISE', now() - interval '2 days', null, null, null, null, 0),
 (pg_temp.id(204), pg_temp.id(101), pg_temp.u('fallou.ndour'), 'RETIREE', now() - interval '8 days', now() - interval '3 days', null, null, null, 1),
 -- Double diplôme à Paris : liste définitive publiée.
 (pg_temp.id(211), pg_temp.id(102), pg_temp.u('aida.sene'), 'RETENUE', now() - interval '50 days', null, now() - interval '10 days', pg_temp.u('admin'), null, 1),
 (pg_temp.id(212), pg_temp.id(102), pg_temp.u('penda.drame'), 'RETENUE', now() - interval '45 days', null, now() - interval '10 days', pg_temp.u('admin'), null, 1),
 (pg_temp.id(213), pg_temp.id(102), pg_temp.u('khadim.sall'), 'LISTE_ATTENTE', now() - interval '40 days', null, now() - interval '10 days', pg_temp.u('admin'), 1, 1),
 (pg_temp.id(214), pg_temp.id(102), pg_temp.u('dieynaba.kebe'), 'NON_RETENUE', now() - interval '38 days', null, now() - interval '10 days', pg_temp.u('admin'), null, 1),
 (pg_temp.id(215), pg_temp.id(102), pg_temp.u('aissatou.seck'), 'DESISTEE', now() - interval '35 days', null, now() - interval '4 days', pg_temp.u('admin'), null, 2),
 -- Séjour d'enseignement : deux enseignants.
 (pg_temp.id(221), pg_temp.id(103), pg_temp.u('ousmane.badji'), 'SOUMISE', now() - interval '3 days', null, null, null, null, 0),
 (pg_temp.id(222), pg_temp.id(103), pg_temp.u('pierre.mendy'), 'SOUMISE', now() - interval '1 day', null, null, null, null, 0),
 -- Génie civil à Paris : offre close, décision à rendre.
 (pg_temp.id(231), pg_temp.id(104), pg_temp.u('serigne.lo'), 'SOUMISE', now() - interval '20 days', null, null, null, null, 0),
 (pg_temp.id(232), pg_temp.id(104), pg_temp.u('djibril.niang'), 'SOUMISE', now() - interval '18 days', null, null, null, null, 0),
 -- L'an dernier : Astou Touré partie un semestre à Saint-Louis.
 (pg_temp.id(241), pg_temp.id(106), pg_temp.u('astou.toure'), 'RETENUE', now() - interval '330 days', null, now() - interval '295 days', pg_temp.u('admin'), null, 1)
on conflict (id) do nothing;

-- Pièces des dossiers (une par type demandé ; le dossier retiré garde les siennes).
insert into piece_candidature_mobilite (id, candidature_id, type_piece, nom_fichier, nom_stocke, taille, deposee_le)
select pg_temp.id(1000 + row_number() over (order by c.id, p.type_piece)::int), c.id, p.type_piece,
  case p.type_piece when 'LETTRE_MOTIVATION' then 'Lettre de motivation.pdf' when 'RELEVES_NOTES' then 'Relevés de notes.pdf'
    when 'CERTIFICAT_LANGUE' then 'Certificat de langue.pdf' when 'CV' then 'CV.pdf' else 'Pièce complémentaire.pdf' end,
  pg_temp.id(1000 + row_number() over (order by c.id, p.type_piece)::int) || '.pdf', 612, c.soumise_le
from candidature_mobilite c join offre_mobilite_piece_demandee p on p.offre_id = c.offre_id
where c.id::text like 'd3200000-%'
on conflict do nothing;

-- ---------- Mobilités ----------
insert into mobilite (id, sens, statut, type_mobilite, annee_universitaire, organisme_id, participant_id, candidature_id,
  nom, prenom, email, programme_origine, filiere_accueil_id, date_debut, date_fin, motif, creee_par_id, creee_le, version) values
 -- Sortantes nées de la liste définitive du double diplôme.
 (pg_temp.id(301), 'SORTANTE', 'PREVUE', 'DOUBLE_DIPLOME', pg_temp.annee(1), pg_temp.org('Institut d’études supérieures de Paris'),
  pg_temp.u('aida.sene'), pg_temp.id(211), null, null, null, null, null, make_date(extract(year from current_date)::int + 1, 9, 1),
  make_date(extract(year from current_date)::int + 3, 7, 15), null, pg_temp.u('admin'), now() - interval '6 days', 0),
 (pg_temp.id(302), 'SORTANTE', 'PREVUE', 'DOUBLE_DIPLOME', pg_temp.annee(1), pg_temp.org('Institut d’études supérieures de Paris'),
  pg_temp.u('penda.drame'), pg_temp.id(212), null, null, null, null, null, make_date(extract(year from current_date)::int + 1, 9, 1),
  make_date(extract(year from current_date)::int + 3, 7, 15), null, pg_temp.u('admin'), now() - interval '6 days', 0),
 -- En cours : Malick Tall fait son semestre à Paris.
 (pg_temp.id(303), 'SORTANTE', 'EN_COURS', 'ECHANGE', pg_temp.annee(0), pg_temp.org('Institut d’études supérieures de Paris'),
  pg_temp.u('malick.tall'), null, null, null, null, null, null, current_date - 60, current_date + 75, null, pg_temp.u('admin'), now() - interval '150 days', 2),
 -- Terminée : le semestre d'Astou Touré l'an dernier.
 (pg_temp.id(304), 'SORTANTE', 'TERMINEE', 'ECHANGE', pg_temp.annee(-1), pg_temp.org('Université du littoral Atlantique'),
  pg_temp.u('astou.toure'), pg_temp.id(241), null, null, null, null, null, current_date - 270, current_date - 120, null, pg_temp.u('admin'), now() - interval '290 days', 3),
 -- Annulée : séjour de recherche reporté.
 (pg_temp.id(305), 'SORTANTE', 'ANNULEE', 'ENSEIGNEMENT_RECHERCHE', pg_temp.annee(0), pg_temp.org('Université du Québec à Trois-Rives'),
  pg_temp.u('abdoulaye.sow'), null, null, null, null, null, null, current_date + 20, current_date + 50,
  'Séjour reporté à l’an prochain à la demande du laboratoire d’accueil.', pg_temp.u('admin'), now() - interval '40 days', 1),
 -- Entrantes : étudiants des partenaires accueillis à l'EPT.
 (pg_temp.id(311), 'ENTRANTE', 'PROPOSEE', 'ECHANGE', pg_temp.annee(0), pg_temp.org('Institut d’études supérieures de Paris'),
  null, null, 'Bernard', 'Lucas', 'lucas.bernard@exemple.invalid', 'Cycle ingénieur — Systèmes électriques (2e année)',
  pg_temp.fil('genie electromecanique'), current_date + 70, current_date + 180, null, pg_temp.u('institut-paris'), now() - interval '2 days', 0),
 (pg_temp.id(312), 'ENTRANTE', 'PREVUE', 'ECHANGE', pg_temp.annee(0), pg_temp.org('Université du Québec à Trois-Rives'),
  null, null, 'Tremblay', 'Marie-Ève', 'marie-eve.tremblay@exemple.invalid', 'Baccalauréat en génie informatique (3e année)',
  pg_temp.fil('genie informatique et telecommunications'), current_date + 65, current_date + 175, null, pg_temp.u('admin'), now() - interval '25 days', 1),
 (pg_temp.id(313), 'ENTRANTE', 'EN_COURS', 'ECHANGE', pg_temp.annee(0), pg_temp.org('Université du littoral Atlantique'),
  null, null, 'Diatta', 'Nafissatou', 'nafissatou.diatta@exemple.invalid', 'Licence de génie civil (3e année)',
  pg_temp.fil('genie civil'), current_date - 50, current_date + 60, null, pg_temp.u('universite-atlantique'), now() - interval '120 days', 2),
 (pg_temp.id(314), 'ENTRANTE', 'REFUSEE', 'ECHANGE', pg_temp.annee(0), pg_temp.org('Institut d’études supérieures de Paris'),
  null, null, 'Martin', 'Hugo', 'hugo.martin@exemple.invalid', 'Licence de mathématiques',
  pg_temp.fil('genie industriel'), current_date + 70, current_date + 180,
  'Le programme d’origine ne correspond à aucune classe de la filière d’accueil.', pg_temp.u('institut-paris'), now() - interval '15 days', 1)
on conflict (id) do nothing;

-- ---------- Historique ----------
insert into historique_mobilite (id, objet, objet_id, action, auteur_id, date_action, details, motif)
select pg_temp.id(5000 + row_number() over (order by v.quand desc)::int), v.objet, v.objet_id, v.action, v.auteur, now() - v.quand, v.details, v.motif
from (values
  ('OFFRE', pg_temp.id(101), 'PUBLICATION_OFFRE', pg_temp.u('admin'), interval '12 days', 'Saisie au nom de l’Université du Québec à Trois-Rives', null),
  ('OFFRE', pg_temp.id(102), 'PUBLICATION_OFFRE', pg_temp.u('institut-paris'), interval '70 days', null, null),
  ('OFFRE', pg_temp.id(102), 'MODIFICATION_OFFRE', pg_temp.u('institut-paris'), interval '55 days', 'Date limite prolongée de dix jours', null),
  ('CANDIDATURE', pg_temp.id(211), 'DECISION_CANDIDATURE', pg_temp.u('admin'), interval '10 days', 'Retenue', null),
  ('CANDIDATURE', pg_temp.id(212), 'DECISION_CANDIDATURE', pg_temp.u('admin'), interval '10 days', 'Retenue', null),
  ('CANDIDATURE', pg_temp.id(213), 'DECISION_CANDIDATURE', pg_temp.u('admin'), interval '10 days', 'Liste d’attente, rang 1', null),
  ('CANDIDATURE', pg_temp.id(214), 'DECISION_CANDIDATURE', pg_temp.u('admin'), interval '10 days', 'Non retenue', 'Moyenne en dessous du seuil fixé par l’Institut.'),
  ('OFFRE', pg_temp.id(102), 'PUBLICATION_LISTE', pg_temp.u('admin'), interval '6 days', '2 retenues, 1 en liste d’attente', null),
  ('MOBILITE', pg_temp.id(301), 'CREATION_MOBILITE', pg_temp.u('admin'), interval '6 days', null, null),
  ('MOBILITE', pg_temp.id(302), 'CREATION_MOBILITE', pg_temp.u('admin'), interval '6 days', null, null),
  ('CANDIDATURE', pg_temp.id(215), 'DESISTEMENT', pg_temp.u('aissatou.seck'), interval '4 days', null, 'J’ai obtenu une bourse pour un autre programme.'),
  ('OFFRE', pg_temp.id(103), 'PUBLICATION_OFFRE', pg_temp.u('universite-atlantique'), interval '5 days', null, null),
  ('CANDIDATURE', pg_temp.id(204), 'RETRAIT_CANDIDATURE', pg_temp.u('fallou.ndour'), interval '3 days', null, null),
  ('OFFRE', pg_temp.id(104), 'CLOTURE_OFFRE', pg_temp.u('institut-paris'), interval '2 days', 'Close avant la date limite', null),
  ('OFFRE', pg_temp.id(105), 'RETRAIT_OFFRE', pg_temp.u('admin'), interval '8 days', null, 'Programme suspendu par l’université partenaire pour cette année.'),
  ('MOBILITE', pg_temp.id(311), 'PROPOSITION_ACCUEIL', pg_temp.u('institut-paris'), interval '2 days', 'Lucas Bernard, génie électromécanique', null),
  ('MOBILITE', pg_temp.id(312), 'ACCEPTATION_ACCUEIL', pg_temp.u('admin'), interval '20 days', null, null),
  ('MOBILITE', pg_temp.id(314), 'REFUS_ACCUEIL', pg_temp.u('admin'), interval '12 days', null, 'Le programme d’origine ne correspond à aucune classe de la filière d’accueil.'),
  ('MOBILITE', pg_temp.id(303), 'CHANGEMENT_STATUT_MOBILITE', pg_temp.u('admin'), interval '60 days', 'Prévue → en cours', null),
  ('MOBILITE', pg_temp.id(305), 'CHANGEMENT_STATUT_MOBILITE', pg_temp.u('admin'), interval '15 days', 'Prévue → annulée', 'Séjour reporté à l’an prochain à la demande du laboratoire d’accueil.')
) v(objet, objet_id, action, auteur, quand, details, motif)
on conflict (id) do nothing;

commit;
