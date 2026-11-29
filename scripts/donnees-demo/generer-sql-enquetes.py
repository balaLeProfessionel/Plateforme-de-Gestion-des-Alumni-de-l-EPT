"""Génère donnees-demo-enquetes.sql : questionnaires, campagnes d'enquête dans tous les statuts, invitations,
réponses, relances et notifications de démonstration.

Usage : python generer-sql-enquetes.py donnees-demo-enquetes.sql

Les questionnaires et les campagnes ont des identifiants fixes (préfixe de5…) : le script est rejouable sans doublon.
Invitations et réponses sont calculées en base au premier chargement, d'après les membres présents : comptes actifs à
l'adresse vérifiée, comme le fait le serveur à l'ouverture. Seuls les comptes de démonstration (…@demo.ept-alumni.invalid)
répondent ; les autres comptes invités (comptes de test, compte modèle) gardent l'enquête à remplir et voient le
bandeau de l'accueil.
"""
import re
import sys

ADMIN = "f7de9858-2346-53fe-a544-d2cc267a6f17"   # admin@demo.ept-alumni.invalid (Mame Diarra Ndour)

# Questionnaires : (numéro, titre, description, verrouillé, sections). Une question : (type, libellé, obligatoire, aide,
# options). Les questions sont numérotées dans l'ordre du questionnaire (1, 2, 3…), toutes sections confondues.
QUESTIONNAIRES = [
    (1, "Enquête d’insertion des diplômés",
     "Situation professionnelle des diplômés un à cinq ans après leur sortie : emploi, secteur, délai d’accès, "
     "adéquation de la formation.", True, [
        ("Situation actuelle", None, [
            ("CHOIX_UNIQUE", "Quelle est votre situation principale aujourd’hui ?", True, None,
             ["En emploi", "En recherche d’emploi", "En poursuite d’études", "Création ou reprise d’entreprise", "Autre"]),
            ("DATE", "Depuis quand êtes-vous dans cette situation ?", False, None, None),
        ]),
        ("Votre emploi", "À remplir si vous travaillez ou si vous avez créé votre entreprise.", [
            ("CHOIX_UNIQUE", "Type de contrat", False, None,
             ["CDI", "CDD", "Freelance / indépendant", "Fonction publique", "Stage ou VIE"]),
            ("CHOIX_UNIQUE", "Secteur d’activité", False, None,
             ["Télécoms et numérique", "Énergie", "BTP et infrastructures", "Industrie et mines", "Aéronautique et transport",
              "Banque, assurance et finance", "Conseil", "Administration publique", "Autre"]),
            ("TEXTE_COURT", "Intitulé de votre poste", False, "Par exemple : ingénieur réseaux, chef de projet travaux.", None),
            ("CHOIX_UNIQUE", "Pays d’exercice", False, None, ["Sénégal", "Autre pays d’Afrique", "France", "Canada", "Autre"]),
            ("NOMBRE", "Combien de mois après le diplôme avez-vous obtenu votre premier emploi ?", False, None, None),
            ("NOMBRE", "Salaire mensuel net (FCFA)", False, "Facultatif, utilisé seulement pour des moyennes.", None),
        ]),
        ("Votre formation", None, [
            ("ECHELLE", "Votre formation à l’EPT correspond-elle à votre emploi actuel ?", False, "1 : pas du tout · 5 : parfaitement", None),
            ("CHOIX_MULTIPLE", "Quels acquis de l’EPT vous servent le plus ?", False, None,
             ["Rigueur scientifique et mathématiques", "Programmation et outils numériques", "Gestion de projet",
              "Travail en équipe", "Communication écrite et orale", "Discipline et résistance au stress"]),
            ("ECHELLE", "Recommanderiez-vous l’EPT à un jeune bachelier ?", False, "1 : non · 5 : sans hésiter", None),
            ("TEXTE_LONG", "Quelles compétences auriez-vous aimé acquérir davantage ?", False, None, None),
        ]),
    ]),
    (2, "Satisfaction des élèves — semestre",
     "Avis des élèves sur les enseignements et la vie à l’école, recueilli chaque fin de semestre.", True, [
        ("Les enseignements", None, [
            ("ECHELLE", "Qualité globale des cours ce semestre", True, "1 : très insuffisante · 5 : excellente", None),
            ("ECHELLE", "Charge de travail", False, "1 : légère · 5 : très lourde", None),
            ("CHOIX_MULTIPLE", "Ressources que vous utilisez pour travailler", False, None,
             ["Polycopiés", "Vidéos en ligne", "Bibliothèque", "Séances de travaux pratiques", "Tutorat entre élèves", "Outils d’IA"]),
            ("TEXTE_COURT", "Le cours qui vous a le plus apporté", False, None, None),
        ]),
        ("Vie à l’école", None, [
            ("ECHELLE", "Internat et restauration", False, "1 : très insatisfait · 5 : très satisfait", None),
            ("CHOIX_UNIQUE", "Participez-vous à un club ou à une association de l’école ?", False, None,
             ["Oui, régulièrement", "De temps en temps", "Non"]),
            ("TEXTE_LONG", "Une chose à améliorer en priorité", True, None, None),
        ]),
    ]),
    (3, "Bilan de stage",
     "Retour des élèves après leur stage : organisme, encadrement, débouchés.", True, [
        ("Votre stage", None, [
            ("CHOIX_UNIQUE", "Type de stage", True, None,
             ["Stage ouvrier", "Stage de maîtrise", "Stage de fin d’études", "Stage de recherche"]),
            ("TEXTE_COURT", "Organisme d’accueil", True, None, None),
            ("NOMBRE", "Durée du stage (en semaines)", False, None, None),
            ("DATE", "Date de début", False, None, None),
        ]),
        ("Votre avis", None, [
            ("ECHELLE", "Qualité de l’encadrement dans l’organisme", False, "1 : absent · 5 : excellent", None),
            ("ECHELLE", "Lien entre les missions et votre formation", False, "1 : aucun · 5 : très fort", None),
            ("CHOIX_UNIQUE", "Vous a-t-on proposé un emploi ou un nouveau stage ?", False, None, ["Oui", "Non", "En discussion"]),
            ("TEXTE_LONG", "Un conseil aux élèves qui partent en stage", False, None, None),
        ]),
    ]),
    (4, "Besoins en formation continue",
     "Thèmes et formats de formation que les diplômés aimeraient suivre à l’EPT.", True, [
        ("Vos besoins", None, [
            ("CHOIX_MULTIPLE", "Thèmes qui vous intéressent", True, None,
             ["Data et intelligence artificielle", "Cybersécurité", "Management et leadership", "Énergies renouvelables",
              "Finance de projet", "BIM et maquette numérique", "Maintenance industrielle 4.0"]),
            ("CHOIX_UNIQUE", "Format préféré", False, None, ["Présentiel à Thiès", "En ligne", "Hybride"]),
            ("NOMBRE", "Jours de formation par an que vous pourriez suivre", False, None, None),
            ("TEXTE_LONG", "Une formation précise que l’EPT devrait proposer ?", False, None, None),
        ]),
    ]),
    (5, "Retour sur la Journée des anciens",
     "Questionnaire court envoyé aux participants après la Journée des anciens.", False, [
        ("Votre avis", None, [
            ("ECHELLE", "Satisfaction globale", True, "1 : déçu · 5 : ravi", None),
            ("CHOIX_MULTIPLE", "Vos moments préférés", False, None,
             ["Conférence d’ouverture", "Tables rondes métiers", "Visite des laboratoires", "Match de football", "Dîner de gala"]),
            ("TEXTE_LONG", "Vos suggestions pour l’an prochain", False, None, None),
        ]),
    ]),
]


def id_questionnaire(q): return f"de500000-0000-4000-8000-{q:012d}"
def id_section(q, s): return f"de51000{q}-0000-4000-8000-{s:012d}"
def id_question(q, n): return f"de52000{q}-0000-4000-8000-{n:012d}"
def id_option(q, n, o): return f"de53000{q}-0000-4000-8000-{n * 100 + o:012d}"
def id_campagne(c): return f"de540000-0000-4000-8000-{c:012d}"


def texte(v):
    return "null" if v is None else "'" + v.replace("'", "''") + "'"


def sql_questionnaires():
    lignes = []
    for q, titre, description, verrouille, sections in QUESTIONNAIRES:
        lignes.append(
            "insert into questionnaires_enquete (id, code, titre, description, modele, verrouille, version, cree_le, modifie_le, cree_par_id)\n"
            f"values ('{id_questionnaire(q)}', null, {texte(titre)}, {texte(description)}, false, {str(verrouille).lower()}, 0,\n"
            f"  now() - interval '{90 - q * 7} days', now() - interval '{80 - q * 7} days', '{ADMIN}') on conflict (id) do nothing;")
        numero = 0
        for s, (titre_section, description_section, questions) in enumerate(sections):
            lignes.append(
                "insert into sections_questionnaire_enquete (id, questionnaire_id, ordre, titre, description)\n"
                f"values ('{id_section(q, s + 1)}', '{id_questionnaire(q)}', {s}, {texte(titre_section)}, "
                f"{texte(description_section)}) on conflict (id) do nothing;")
            for ordre, (type_q, libelle, obligatoire, aide, options) in enumerate(questions):
                numero += 1
                lignes.append(
                    "insert into questions_enquete (id, section_id, ordre, type, libelle, obligatoire, aide)\n"
                    f"values ('{id_question(q, numero)}', '{id_section(q, s + 1)}', {ordre}, '{type_q}', {texte(libelle)}, "
                    f"{str(obligatoire).lower()}, {texte(aide)}) on conflict (id) do nothing;")
                for o, libelle_option in enumerate(options or []):
                    lignes.append(
                        "insert into options_question_enquete (id, question_id, ordre, libelle) values "
                        f"('{id_option(q, numero, o + 1)}', '{id_question(q, numero)}', {o}, {texte(libelle_option)}) on conflict (id) do nothing;")
    return "\n".join(lignes)


# Réponses et campagnes, calculées en base. Les repères @q1.3@ (question 3 du questionnaire 1) et @o1.3.2@ (option 2 de
# cette question) sont remplacés par les identifiants fixes ; @c4@ par celui de la campagne 4.
CORPS = r"""
-- Outils de la session (schéma temporaire, rien ne reste en base).
create or replace function pg_temp.tirer(poids int[]) returns int language plpgsql as $$
declare total int := 0; cumul int := 0; r float8; i int;
begin
  foreach i in array poids loop total := total + i; end loop;
  r := random() * total;
  for i in 1 .. array_length(poids, 1) loop
    cumul := cumul + poids[i];
    if r < cumul then return i; end if;
  end loop;
  return array_length(poids, 1);
end $$;

create or replace function pg_temp.parmi(valeurs text[]) returns text language sql as $$
  select valeurs[1 + floor(random() * array_length(valeurs, 1))::int] $$;

create or replace function pg_temp.date_fr(t timestamptz) returns text language sql as $$
  select extract(day from t at time zone 'Africa/Dakar')::int || ' ' ||
    (array['janvier','février','mars','avril','mai','juin','juillet','août','septembre','octobre','novembre','décembre'])
      [extract(month from t at time zone 'Africa/Dakar')::int] || ' ' || extract(year from t at time zone 'Africa/Dakar')::int
    || ' à ' || to_char(t at time zone 'Africa/Dakar', 'HH24"h"MI') $$;

create or replace function pg_temp.rq(reponse uuid, question uuid, p_texte text default null, p_nombre numeric default null,
                                      p_date date default null) returns uuid language sql as $$
  insert into reponses_question_enquete (id, reponse_id, question_id, texte, nombre, date)
  values (gen_random_uuid(), reponse, question, p_texte, p_nombre, p_date) returning id $$;

create or replace function pg_temp.choix(reponse uuid, question uuid, options uuid[]) returns void language plpgsql as $$
declare ligne uuid; o uuid;
begin
  if options is null or array_length(options, 1) is null then return; end if;
  ligne := pg_temp.rq(reponse, question);
  foreach o in array options loop
    insert into reponse_question_option_enquete (reponse_question_id, option_id) values (ligne, o);
  end loop;
end $$;

-- Quelques options parmi une liste, chacune avec sa probabilité ; au moins une.
create or replace function pg_temp.plusieurs(options uuid[], probabilites float8[]) returns uuid[] language plpgsql as $$
declare resultat uuid[] := '{}'; i int;
begin
  for i in 1 .. array_length(options, 1) loop
    if random() < probabilites[i] then resultat := resultat || options[i]; end if;
  end loop;
  if array_length(resultat, 1) is null then resultat := array[options[1 + floor(random() * array_length(options, 1))::int]]; end if;
  return resultat;
end $$;

-- Note de 1 à 5 tirée selon des poids.
create or replace function pg_temp.note(poids int[]) returns numeric language sql as $$ select pg_temp.tirer(poids)::numeric $$;

-- Invite les comptes actifs à l'adresse vérifiée qui correspondent au ciblage, comme le serveur à l'ouverture.
create or replace function pg_temp.inviter(campagne uuid, le timestamptz) returns int language plpgsql as $$
declare n int;
begin
  insert into invitations_enquete (id, campagne_id, utilisateur_id, cree_le)
  select md5(campagne::text || u.id::text)::uuid, campagne, u.id, le
  from utilisateur u
  where u.email_verifie and u.statut_compte = 'ACTIF'
    and exists (select 1 from campagne_enquete_role r where r.campagne_id = campagne and r.role = u.role
      and (u.role <> 'ALUMNI' or not exists (select 1 from campagne_enquete_promotion p where p.campagne_id = campagne)
           or u.annee_sortie in (select p.annee from campagne_enquete_promotion p where p.campagne_id = campagne))
      and (u.role <> 'ETUDIANT' or not exists (select 1 from campagne_enquete_classe c where c.campagne_id = campagne)
           or u.classe in (select c.classe from campagne_enquete_classe c where c.campagne_id = campagne)))
    and (not exists (select 1 from campagne_enquete_filiere f where f.campagne_id = campagne)
         or u.filiere_id in (select f.filiere_id from campagne_enquete_filiere f where f.campagne_id = campagne))
  on conflict (id) do nothing;
  select count(*) into n from invitations_enquete where campagne_id = campagne;
  update campagnes_enquete set nombre_invites = n where id = campagne;
  return n;
end $$;

-- Personnes qui n'avaient pas encore envoyé leur réponse à un instant donné.
create or replace function pg_temp.non_repondants(campagne uuid, le timestamptz) returns table (utilisateur_id uuid) language sql as $$
  select i.utilisateur_id from invitations_enquete i
  where i.campagne_id = campagne
    and not exists (select 1 from reponses_enquete r where r.invitation_id = i.id and r.soumise_le is not null and r.soumise_le < le) $$;

-- Trace un envoi ; avec une notification de la cloche si demandé (campagnes récentes).
create or replace function pg_temp.relance(campagne uuid, type_relance text, le timestamptz, par uuid, notifier boolean)
returns void language plpgsql as $$
declare c record; titre_notif text; message_notif text; n int;
begin
  select * into c from campagnes_enquete where id = campagne;
  if type_relance = 'OUVERTURE' then
    select count(*) into n from invitations_enquete where campagne_id = campagne;
    titre_notif := 'Nouvelle enquête : ' || c.titre;
    message_notif := 'Votre avis compte : répondez avant le ' || pg_temp.date_fr(c.date_cloture) || '.';
  else
    select count(*) into n from pg_temp.non_repondants(campagne, le);
    titre_notif := 'Rappel : enquête « ' || c.titre || ' »';
    message_notif := 'Il vous reste jusqu’au ' || pg_temp.date_fr(c.date_cloture)
      || ' pour répondre. Votre réponse est enregistrée au fil de la saisie.';
  end if;
  insert into relances_enquete (id, campagne_id, type, nombre_destinataires, envoyee_le, envoyee_par_id)
  values (md5(campagne::text || type_relance || le::text)::uuid, campagne, type_relance, n, le, par) on conflict (id) do nothing;
  if not notifier then return; end if;
  insert into notifications (id, destinataire_id, type, titre, message, lien, lue, cree_le)
  select md5(campagne::text || type_relance || d.utilisateur_id::text)::uuid, d.utilisateur_id, 'ENQUETE', titre_notif,
    message_notif, '/enquetes/' || campagne,
    exists (select 1 from invitations_enquete i join reponses_enquete r on r.invitation_id = i.id
            where i.campagne_id = campagne and i.utilisateur_id = d.utilisateur_id and r.soumise_le is not null),
    le
  from (select utilisateur_id from invitations_enquete where campagne_id = campagne and type_relance = 'OUVERTURE'
        union all select utilisateur_id from pg_temp.non_repondants(campagne, le) where type_relance <> 'OUVERTURE') d
  on conflict (id) do nothing;
end $$;

-- Réponses des comptes de démonstration : part qui a envoyé, part encore en cours de saisie. Les instants d'envoi se
-- concentrent après l'annonce et les rappels, comme dans la réalité.
create or replace function pg_temp.repondre(campagne uuid, part_envoyee float8, part_en_cours float8, questionnaire int)
returns void language plpgsql as $$
declare c record; inv record; r float8; reponse uuid; debut timestamptz; fin timestamptz; envoi timestamptz;
begin
  select * into c from campagnes_enquete where id = campagne;
  debut := coalesce(c.ouverte_le, c.date_ouverture);
  fin := least(now() - interval '20 minutes', c.date_cloture - interval '1 hour');
  for inv in
    select i.id, u.annee_sortie, u.classe, f.nom as filiere
    from invitations_enquete i join utilisateur u on u.id = i.utilisateur_id left join filiere f on f.id = u.filiere_id
    where i.campagne_id = campagne and u.email like '%@demo.ept-alumni.invalid'
    order by md5(i.id::text)
  loop
    r := random();
    continue when r >= part_envoyee + part_en_cours;
    reponse := md5('reponse' || inv.id::text)::uuid;
    envoi := debut + (power(random(), 1.8) * extract(epoch from fin - debut)) * interval '1 second';
    if r < part_envoyee then
      insert into reponses_enquete (id, invitation_id, statut, commencee_le, modifiee_le, soumise_le)
      values (reponse, inv.id, 'SOUMISE', envoi - (3 + random() * 20) * interval '1 minute', envoi, envoi);
    else
      insert into reponses_enquete (id, invitation_id, statut, commencee_le, modifiee_le, soumise_le)
      values (reponse, inv.id, 'EN_COURS', envoi, envoi + (1 + random() * 6) * interval '1 minute', null);
    end if;
    if questionnaire = 1 then
      perform pg_temp.repondre_insertion(reponse, inv.filiere, inv.annee_sortie, debut, r < part_envoyee);
    elsif questionnaire = 2 then
      perform pg_temp.repondre_satisfaction(reponse, r < part_envoyee);
    else
      perform pg_temp.repondre_stage(reponse, inv.classe, debut, r < part_envoyee);
    end if;
  end loop;
end $$;

-- Enquête d'insertion : situation, puis emploi (secteur selon la filière, salaire selon le pays et l'ancienneté),
-- puis regard sur la formation. Une réponse en cours de saisie s'arrête après la première section.
create or replace function pg_temp.repondre_insertion(reponse uuid, filiere text, promo int, ouverture timestamptz, complete boolean)
returns void language plpgsql as $$
declare situation int; secteur int; pays int; contrat int; anciennete int; salaire numeric; poids_secteur int[];
        postes text[];
begin
  situation := pg_temp.tirer(array[72, 10, 10, 5, 3]);
  perform pg_temp.choix(reponse, '@q1.1@', array[(array['@o1.1.1@','@o1.1.2@','@o1.1.3@','@o1.1.4@','@o1.1.5@']::uuid[])[situation]]);
  if random() < 0.85 then
    perform pg_temp.rq(reponse, '@q1.2@', p_date => least((ouverture - interval '20 days')::date,
      make_date(coalesce(promo, 2022), 8, 1) + (random() * 420)::int));
  end if;
  if not complete then return; end if;

  if situation in (1, 4) then
    contrat := case when situation = 4 then 3 else pg_temp.tirer(array[55, 20, 8, 12, 5]) end;
    perform pg_temp.choix(reponse, '@q1.3@', array[(array['@o1.3.1@','@o1.3.2@','@o1.3.3@','@o1.3.4@','@o1.3.5@']::uuid[])[contrat]]);
    -- Secteurs : Télécoms, Énergie, BTP, Industrie, Aéronautique, Banque, Conseil, Administration, Autre.
    poids_secteur := case
      when filiere ilike '%informatique%' then array[60, 2, 2, 3, 1, 17, 12, 2, 1]
      when filiere ilike '%civil%' then array[2, 5, 66, 6, 1, 3, 7, 9, 1]
      when filiere ilike '%électroméca%' then array[6, 45, 6, 33, 2, 1, 4, 2, 1]
      when filiere ilike '%industriel%' then array[8, 10, 6, 36, 4, 16, 16, 2, 2]
      when filiere ilike '%aéro%' then array[4, 6, 2, 14, 64, 2, 6, 1, 1]
      else array[20, 10, 15, 15, 5, 10, 15, 5, 5] end;
    secteur := pg_temp.tirer(poids_secteur);
    perform pg_temp.choix(reponse, '@q1.4@', array[(array['@o1.4.1@','@o1.4.2@','@o1.4.3@','@o1.4.4@','@o1.4.5@','@o1.4.6@','@o1.4.7@','@o1.4.8@','@o1.4.9@']::uuid[])[secteur]]);
    postes := case secteur
      when 1 then array['Ingénieur réseaux', 'Développeuse full stack', 'Ingénieur cybersécurité', 'Data engineer', 'Architecte cloud', 'Ingénieure radio', 'Chef de projet SI']
      when 2 then array['Ingénieur exploitation centrale', 'Chargée d’études photovoltaïques', 'Ingénieur maintenance électrique', 'Responsable réseau de distribution']
      when 3 then array['Ingénieur structures', 'Conductrice de travaux', 'Chef de chantier routes', 'Ingénieur méthodes BTP', 'Chargé d’affaires génie civil']
      when 4 then array['Ingénieur maintenance', 'Responsable production', 'Ingénieure procédés', 'Ingénieur qualité', 'Responsable HSE']
      when 5 then array['Ingénieur navigabilité', 'Ingénieure calcul de structures', 'Ingénieur maintenance aéronautique', 'Planificatrice MRO']
      when 6 then array['Analyste risques', 'Data analyst', 'Ingénieur financier', 'Chargée de conformité', 'Développeur fintech']
      when 7 then array['Consultant SI', 'Consultante en organisation', 'Business analyst', 'Consultant data']
      when 8 then array['Ingénieur des travaux publics', 'Cheffe de division infrastructures', 'Chargé de mission numérique']
      else array['Fondateur de start-up', 'Enseignant-chercheur', 'Chargée de projet ONG'] end;
    if situation = 4 then postes := array['Fondateur et dirigeant', 'Cofondatrice, directrice technique', 'Gérant d’un bureau d’études']; end if;
    perform pg_temp.rq(reponse, '@q1.5@', p_texte => pg_temp.parmi(postes));
    pays := pg_temp.tirer(array[70, 10, 12, 5, 3]);
    perform pg_temp.choix(reponse, '@q1.6@', array[(array['@o1.6.1@','@o1.6.2@','@o1.6.3@','@o1.6.4@','@o1.6.5@']::uuid[])[pays]]);
    perform pg_temp.rq(reponse, '@q1.7@', p_nombre => (1 + floor(power(random(), 2) * 14))::numeric);
    if random() < 0.8 then
      anciennete := greatest(0, extract(year from ouverture)::int - coalesce(promo, 2022));
      salaire := case pays
        when 1 then 420000 + anciennete * 70000 + random() * 350000
        when 2 then 650000 + anciennete * 90000 + random() * 450000
        when 3 then 1900000 + anciennete * 140000 + random() * 600000
        when 4 then 2400000 + anciennete * 160000 + random() * 700000
        else 1000000 + anciennete * 100000 + random() * 600000 end;
      perform pg_temp.rq(reponse, '@q1.8@', p_nombre => round(salaire / 5000) * 5000);
    end if;
  end if;

  perform pg_temp.rq(reponse, '@q1.9@', p_nombre => case when situation = 1 then pg_temp.note(array[2, 6, 22, 42, 28]) else pg_temp.note(array[5, 12, 33, 32, 18]) end);
  perform pg_temp.choix(reponse, '@q1.10@', pg_temp.plusieurs(array['@o1.10.1@','@o1.10.2@','@o1.10.3@','@o1.10.4@','@o1.10.5@','@o1.10.6@']::uuid[],
    array[0.7, case when filiere ilike '%informatique%' then 0.85 else 0.35 end, 0.45, 0.55, 0.2, 0.5]));
  perform pg_temp.rq(reponse, '@q1.11@', p_nombre => pg_temp.note(array[1, 3, 10, 36, 50]));
  if random() < 0.55 then
    perform pg_temp.rq(reponse, '@q1.12@', p_texte => pg_temp.parmi(array[
      'Davantage de gestion de projet appliquée : budgets, plannings, relations avec les clients. On l’apprend sur le tas.',
      'L’anglais professionnel. Les réunions avec les partenaires se font souvent en anglais et j’ai dû rattraper seul.',
      'Plus de cloud et de DevOps : Kubernetes, Terraform, CI/CD. C’est ce que tous les employeurs demandent aujourd’hui.',
      'Des notions de droit des contrats et de marchés publics, indispensables dès qu’on répond à un appel d’offres.',
      'La prise de parole en public et la rédaction de rapports courts et clairs.',
      'Un vrai module d’entrepreneuriat : business plan, levée de fonds, statut juridique.',
      'La data science appliquée à l’industrie : maintenance prédictive, analyse de séries temporelles.',
      'Plus de pratique sur les logiciels du métier (Robot, Revit, AutoCAD Civil 3D) avant le premier poste.',
      'Le management d’équipe : on se retrouve vite à encadrer des techniciens plus âgés que soi.',
      'La finance d’entreprise : lire un bilan, calculer la rentabilité d’un projet.',
      'Les normes de sécurité et d’environnement (ISO 45001, ISO 14001), très attendues dans l’industrie.',
      'Davantage de stages longs en entreprise, plutôt que des projets d’école.',
      'La cybersécurité, même pour ceux qui ne sont pas en informatique.',
      'Rien de particulier : la formation m’a bien préparé, surtout la rigueur et la capacité à apprendre vite.']));
  end if;
end $$;

create or replace function pg_temp.repondre_satisfaction(reponse uuid, complete boolean) returns void language plpgsql as $$
begin
  perform pg_temp.rq(reponse, '@q2.1@', p_nombre => pg_temp.note(array[4, 10, 30, 40, 16]));
  perform pg_temp.rq(reponse, '@q2.2@', p_nombre => pg_temp.note(array[2, 6, 25, 40, 27]));
  perform pg_temp.choix(reponse, '@q2.3@', pg_temp.plusieurs(array['@o2.3.1@','@o2.3.2@','@o2.3.3@','@o2.3.4@','@o2.3.5@','@o2.3.6@']::uuid[],
    array[0.75, 0.7, 0.3, 0.5, 0.35, 0.55]));
  if not complete then return; end if;
  if random() < 0.7 then
    perform pg_temp.rq(reponse, '@q2.4@', p_texte => pg_temp.parmi(array['Analyse numérique', 'Résistance des matériaux',
      'Programmation orientée objet', 'Réseaux et télécommunications', 'Thermodynamique', 'Bases de données',
      'Électronique de puissance', 'Recherche opérationnelle', 'Mécanique des fluides', 'Probabilités et statistiques']));
  end if;
  perform pg_temp.rq(reponse, '@q2.5@', p_nombre => pg_temp.note(array[12, 22, 34, 24, 8]));
  perform pg_temp.choix(reponse, '@q2.6@', array[(array['@o2.6.1@','@o2.6.2@','@o2.6.3@']::uuid[])[pg_temp.tirer(array[35, 40, 25])]]);
  perform pg_temp.rq(reponse, '@q2.7@', p_texte => pg_temp.parmi(array[
    'La connexion Wi-Fi à l’internat : impossible de suivre une vidéo de cours le soir.',
    'Mieux répartir les examens : trois épreuves la même semaine, c’est trop.',
    'Ouvrir la bibliothèque plus tard le soir et le week-end.',
    'Plus de séances de travaux pratiques, moins de cours magistraux.',
    'Des menus plus variés à la restauration, surtout le soir.',
    'Publier les notes plus vite pour savoir où on en est avant les rattrapages.',
    'Mettre les supports de cours en ligne avant les séances.',
    'Davantage de rencontres avec les anciens pour parler stages et métiers.',
    'Réparer les climatiseurs des salles du bâtiment B.',
    'Un vrai espace de travail en groupe, avec des tableaux et des prises électriques.',
    'Les transports vers Thiès le week-end : un bus de l’école serait le bienvenu.',
    'Plus de projets en lien avec des entreprises.']));
end $$;

create or replace function pg_temp.repondre_stage(reponse uuid, classe text, ouverture timestamptz, complete boolean)
returns void language plpgsql as $$
declare type_stage int;
begin
  type_stage := case when classe = 'DIC3' then pg_temp.tirer(array[0, 2, 8, 1]) else pg_temp.tirer(array[3, 7, 0, 1]) end;
  perform pg_temp.choix(reponse, '@q3.1@', array[(array['@o3.1.1@','@o3.1.2@','@o3.1.3@','@o3.1.4@']::uuid[])[type_stage]]);
  perform pg_temp.rq(reponse, '@q3.2@', p_texte => pg_temp.parmi(array['Sonatel', 'Senelec', 'Saloum Analytics', 'Teranga Télécom',
    'Baobab Énergie', 'Eiffage Sénégal', 'Ciments du Sahel', 'Industries Chimiques du Sénégal', 'AéroTech Ingénierie',
    'Air Sénégal', 'Cap-Vert Construction', 'Wave Mobile Money', 'AGEROUTE', 'Laboratoire de l’EPT']));
  if not complete then return; end if;
  perform pg_temp.rq(reponse, '@q3.3@', p_nombre => (case type_stage when 1 then 6 when 3 then 20 + floor(random() * 5) else 8 + floor(random() * 5) end)::numeric);
  perform pg_temp.rq(reponse, '@q3.4@', p_date => (ouverture - interval '120 days')::date + (random() * 30)::int);
  perform pg_temp.rq(reponse, '@q3.5@', p_nombre => pg_temp.note(array[4, 8, 22, 40, 26]));
  perform pg_temp.rq(reponse, '@q3.6@', p_nombre => pg_temp.note(array[3, 9, 26, 38, 24]));
  perform pg_temp.choix(reponse, '@q3.7@', array[(array['@o3.7.1@','@o3.7.2@','@o3.7.3@']::uuid[])[
    case when type_stage = 3 then pg_temp.tirer(array[40, 35, 25]) else pg_temp.tirer(array[10, 80, 10]) end]]);
  if random() < 0.6 then
    perform pg_temp.rq(reponse, '@q3.8@', p_texte => pg_temp.parmi(array[
      'Posez des questions dès la première semaine : les encadrants sont occupés mais aiment les stagiaires curieux.',
      'Tenez un journal de bord quotidien, le rapport s’écrit ensuite presque tout seul.',
      'Négociez un sujet précis dès le début, sinon on vous donnera des tâches au fil de l’eau.',
      'Allez sur le terrain même si on ne vous le demande pas : c’est là qu’on apprend le plus.',
      'Gardez le contact avec votre maître de stage après la fin, c’est comme ça que j’ai eu mon offre.',
      'Soignez la présentation finale devant l’équipe, elle compte autant que le rapport.',
      'N’hésitez pas à contacter les anciens de l’EPT dans l’entreprise : ils aident beaucoup.']));
  end if;
end $$;

do $$
declare n int;
begin
  perform setseed(0.27);

  -- 1. Ouverte, nominative : enquête d'insertion des promotions 2018 à 2024 (annonce, relance manuelle, 2 jours avant J-7).
  if not exists (select 1 from campagnes_enquete where id = '@c1@') then
    insert into campagnes_enquete (id, questionnaire_id, titre, description, anonyme, statut, date_ouverture, date_cloture,
      ouverte_le, nombre_invites, version, cree_le, modifie_le, cree_par_id)
    values ('@c1@', '@quest1@', 'Enquête d’insertion 2026 — promotions 2018 à 2024',
      'Chaque année, l’école suit le parcours de ses diplômés. Vos réponses alimentent le rapport d’insertion présenté au '
      || 'conseil de perfectionnement et aident les élèves à choisir leur voie. Comptez cinq minutes.',
      false, 'OUVERTE', date_trunc('day', now()) - interval '12 days' + interval '8 hours',
      date_trunc('day', now()) + interval '9 days' + interval '18 hours',
      date_trunc('day', now()) - interval '12 days' + interval '8 hours', 0, 0,
      now() - interval '16 days', now() - interval '12 days', '@admin@');
    insert into campagne_enquete_role values ('@c1@', 'ALUMNI');
    insert into campagne_enquete_promotion select '@c1@', a from generate_series(2018, 2024) a;
    n := pg_temp.inviter('@c1@', date_trunc('day', now()) - interval '12 days' + interval '8 hours');
    perform pg_temp.repondre('@c1@', 0.7, 0.1, 1);
    perform pg_temp.relance('@c1@', 'OUVERTURE', date_trunc('day', now()) - interval '12 days' + interval '8 hours', null, true);
    perform pg_temp.relance('@c1@', 'MANUELLE', date_trunc('day', now()) - interval '5 days' + interval '10 hours 30 minutes', '@admin@', true);
  end if;

  -- 2. Ouverte, anonyme : satisfaction des élèves, clôture dans trois jours (rappel J-7 parti, J-2 à venir).
  if not exists (select 1 from campagnes_enquete where id = '@c2@') then
    insert into campagnes_enquete (id, questionnaire_id, titre, description, anonyme, statut, date_ouverture, date_cloture,
      ouverte_le, nombre_invites, version, cree_le, modifie_le, cree_par_id)
    values ('@c2@', '@quest2@', 'Satisfaction des élèves — premier semestre 2026-2027',
      'Questionnaire anonyme : ni votre nom ni la date de votre réponse ne sont visibles. Les résultats sont présentés aux '
      || 'délégués de classe et à la direction des études.',
      true, 'OUVERTE', date_trunc('day', now()) - interval '5 days' + interval '9 hours',
      date_trunc('day', now()) + interval '3 days' + interval '18 hours',
      date_trunc('day', now()) - interval '5 days' + interval '9 hours', 0, 0,
      now() - interval '8 days', now() - interval '5 days', '@admin@');
    insert into campagne_enquete_role values ('@c2@', 'ETUDIANT');
    n := pg_temp.inviter('@c2@', date_trunc('day', now()) - interval '5 days' + interval '9 hours');
    perform pg_temp.repondre('@c2@', 0.45, 0.12, 2);
    perform pg_temp.relance('@c2@', 'OUVERTURE', date_trunc('day', now()) - interval '5 days' + interval '9 hours', null, true);
    perform pg_temp.relance('@c2@', 'J_MOINS_7', date_trunc('day', now()) - interval '4 days' + interval '18 hours', null, true);
  end if;

  -- 3. Programmée : besoins en formation continue, ouverture dans quatre jours (le serveur l'ouvrira et invitera).
  if not exists (select 1 from campagnes_enquete where id = '@c3@') then
    insert into campagnes_enquete (id, questionnaire_id, titre, description, anonyme, statut, date_ouverture, date_cloture,
      ouverte_le, nombre_invites, version, cree_le, modifie_le, cree_par_id)
    values ('@c3@', '@quest4@', 'Besoins en formation continue des diplômés',
      'L’EPT prépare une offre de formation continue pour ses anciens. Dites-nous ce qui vous serait utile.',
      false, 'PROGRAMMEE', date_trunc('day', now()) + interval '4 days' + interval '8 hours',
      date_trunc('day', now()) + interval '25 days' + interval '18 hours', null, 0, 0,
      now() - interval '2 days', now() - interval '1 day', '@admin@');
    insert into campagne_enquete_role values ('@c3@', 'ALUMNI');
  end if;

  -- 4. Brouillon : retour sur la Journée des anciens (questionnaire encore modifiable).
  if not exists (select 1 from campagnes_enquete where id = '@c4@') then
    insert into campagnes_enquete (id, questionnaire_id, titre, description, anonyme, statut, date_ouverture, date_cloture,
      ouverte_le, nombre_invites, version, cree_le, modifie_le, cree_par_id)
    values ('@c4@', '@quest5@', 'Retour sur la Journée des anciens 2026', null,
      false, 'BROUILLON', date_trunc('day', now()) + interval '20 days' + interval '8 hours',
      date_trunc('day', now()) + interval '34 days' + interval '18 hours', null, 0, 0,
      now() - interval '1 day', now() - interval '3 hours', '@admin@');
    insert into campagne_enquete_role values ('@c4@', 'ALUMNI'), ('@c4@', 'ETUDIANT'), ('@c4@', 'PERSONNEL');
  end if;

  -- 5. Clôturée : bilan des stages d'été des DIC2 et DIC3 (résultats complets, export).
  if not exists (select 1 from campagnes_enquete where id = '@c5@') then
    insert into campagnes_enquete (id, questionnaire_id, titre, description, anonyme, statut, date_ouverture, date_cloture,
      ouverte_le, cloturee_le, nombre_invites, version, cree_le, modifie_le, cree_par_id)
    values ('@c5@', '@quest3@', 'Bilan des stages d’été 2026',
      'Votre retour aide le service des stages à choisir les organismes partenaires de l’an prochain.',
      false, 'CLOTUREE', date_trunc('day', now()) - interval '60 days' + interval '8 hours',
      date_trunc('day', now()) - interval '30 days' + interval '18 hours',
      date_trunc('day', now()) - interval '60 days' + interval '8 hours',
      date_trunc('day', now()) - interval '30 days' + interval '18 hours', 0, 0,
      now() - interval '63 days', now() - interval '30 days', '@admin@');
    insert into campagne_enquete_role values ('@c5@', 'ETUDIANT');
    insert into campagne_enquete_classe values ('@c5@', 'DIC2'), ('@c5@', 'DIC3');
    n := pg_temp.inviter('@c5@', date_trunc('day', now()) - interval '60 days' + interval '8 hours');
    perform pg_temp.repondre('@c5@', 0.74, 0.08, 3);
    perform pg_temp.relance('@c5@', 'OUVERTURE', date_trunc('day', now()) - interval '60 days' + interval '8 hours', null, false);
    perform pg_temp.relance('@c5@', 'J_MOINS_7', date_trunc('day', now()) - interval '37 days' + interval '18 hours', null, false);
    perform pg_temp.relance('@c5@', 'J_MOINS_2', date_trunc('day', now()) - interval '32 days' + interval '18 hours', null, false);
  end if;

  -- 6. Archivée : enquête d'insertion de l'an dernier (promotions 2017 à 2023).
  if not exists (select 1 from campagnes_enquete where id = '@c6@') then
    insert into campagnes_enquete (id, questionnaire_id, titre, description, anonyme, statut, date_ouverture, date_cloture,
      ouverte_le, cloturee_le, archivee_le, nombre_invites, version, cree_le, modifie_le, cree_par_id)
    values ('@c6@', '@quest1@', 'Enquête d’insertion 2025 — promotions 2017 à 2023',
      'Édition 2025 du suivi des diplômés.', false, 'ARCHIVEE',
      date_trunc('day', now()) - interval '380 days' + interval '8 hours', date_trunc('day', now()) - interval '352 days' + interval '18 hours',
      date_trunc('day', now()) - interval '380 days' + interval '8 hours', date_trunc('day', now()) - interval '352 days' + interval '18 hours',
      date_trunc('day', now()) - interval '300 days', 0, 0, now() - interval '385 days', now() - interval '300 days', '@admin@');
    insert into campagne_enquete_role values ('@c6@', 'ALUMNI');
    insert into campagne_enquete_promotion select '@c6@', a from generate_series(2017, 2023) a;
    n := pg_temp.inviter('@c6@', date_trunc('day', now()) - interval '380 days' + interval '8 hours');
    perform pg_temp.repondre('@c6@', 0.66, 0.06, 1);
    perform pg_temp.relance('@c6@', 'OUVERTURE', date_trunc('day', now()) - interval '380 days' + interval '8 hours', null, false);
    perform pg_temp.relance('@c6@', 'J_MOINS_7', date_trunc('day', now()) - interval '359 days' + interval '18 hours', null, false);
    perform pg_temp.relance('@c6@', 'J_MOINS_2', date_trunc('day', now()) - interval '354 days' + interval '18 hours', null, false);
    perform pg_temp.relance('@c6@', 'MANUELLE', date_trunc('day', now()) - interval '366 days' + interval '11 hours', '@admin@', false);
  end if;
end $$;
"""


def remplacer(corps):
    def repere(m):
        parties = m.group(1)
        if parties.startswith("quest"):
            return id_questionnaire(int(parties[5:]))
        if parties == "admin":
            return ADMIN
        if parties.startswith("c"):
            return id_campagne(int(parties[1:]))
        nombres = [int(x) for x in parties[1:].split(".")]
        if parties[0] == "q":
            return id_question(*nombres)
        return id_option(*nombres)
    return re.sub(r"@((?:quest\d+|admin|c\d+|[qo][\d.]+))@", repere, corps)


ENTETE = """-- Données de démonstration du module Enquêtes, générées par generer-sql-enquetes.py (ne pas modifier à la main).
-- Chargées après les autres données de démonstration (membres, filières, classes des étudiants).
-- Rejouable : questionnaires et campagnes ont des identifiants fixes ; une campagne déjà présente n'est pas recréée.
--
--   * 5 questionnaires : insertion des diplômés (12 questions, les 7 types), satisfaction des élèves, bilan de stage,
--     besoins en formation continue, retour sur la Journée des anciens (non verrouillé, modifiable) ;
--   * 6 campagnes, une par statut : deux ouvertes (insertion 2026 nominative, satisfaction des élèves anonyme), une
--     programmée, un brouillon, une clôturée (bilan des stages), une archivée (insertion 2025) ;
--   * invitations calculées comme à l'ouverture ; réponses envoyées ou en cours des seuls comptes de démonstration ;
--     annonces, rappels et relance manuelle tracés, avec leurs notifications pour les campagnes ouvertes.
"""


def main():
    if len(sys.argv) != 2:
        sys.exit("Usage : python generer-sql-enquetes.py donnees-demo-enquetes.sql")
    corps = remplacer(CORPS)
    reste = re.findall(r"@[\w.]+@", corps)
    if reste:
        sys.exit(f"Repères non remplacés : {sorted(set(reste))}")
    with open(sys.argv[1], "w", encoding="utf-8", newline="\n") as sortie:
        sortie.write(ENTETE + "\nbegin;\n\n" + sql_questionnaires() + "\n" + corps + "\ncommit;\n")


if __name__ == "__main__":
    main()
