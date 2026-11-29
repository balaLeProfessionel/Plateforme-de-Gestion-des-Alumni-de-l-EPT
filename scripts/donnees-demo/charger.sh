#!/usr/bin/env bash
# Charge les données de démonstration.
# Usage : scripts/donnees-demo/charger.sh [email-d-un-compte-modele]
#
# - Par défaut : dans la pile Docker de développement (conteneurs alumni-db et alumni-api).
#   Les comptes créés reprennent le mot de passe du compte modèle ; sans lui, ils ne permettent pas
#   de se connecter.
# - Avec DOSSIER_FICHIERS (chargeur de la pile de démonstration, voir demo/) : psql se connecte avec
#   les variables PG* et les fichiers sont écrits directement dans DOSSIER_FICHIERS.
# Le script est rejouable : rien n'est dupliqué.
set -euo pipefail
dossier="$(cd "$(dirname "$0")" && pwd)"
compte_modele="${1:-}"
temporaire="$(mktemp -d)"
trap 'rm -rf "$temporaire"' EXIT

if [ -n "${DOSSIER_FICHIERS:-}" ]; then
  executer_sql() { psql -q -v ON_ERROR_STOP=1 "$@"; }
  deposer_fichiers() { mkdir -p "$DOSSIER_FICHIERS" && tar -C "$DOSSIER_FICHIERS" -xf -; }
  # Copie un fichier déjà déposé (chemins relatifs au dossier des fichiers) ; sans erreur si la source manque.
  copier_fichier() { [ -f "$DOSSIER_FICHIERS/$1" ] && mkdir -p "$(dirname "$DOSSIER_FICHIERS/$2")" && cp "$DOSSIER_FICHIERS/$1" "$DOSSIER_FICHIERS/$2" || true; }
  export PSQL_COMMANDE="psql"
else
  executer_sql() { docker exec -i alumni-db psql -q -v ON_ERROR_STOP=1 -U root -d alumni_db "$@"; }
  # MSYS_NO_PATHCONV : Git Bash (Windows) convertirait les chemins /data/… du conteneur en chemins Windows.
  deposer_fichiers() { MSYS_NO_PATHCONV=1 docker exec -i alumni-api tar -C /data/alumni/photos -xf -; }
  copier_fichier() { MSYS_NO_PATHCONV=1 docker exec alumni-api sh -c 'cd /data/alumni/photos && [ -f "$1" ] && mkdir -p "$(dirname "$2")" && cp "$1" "$2" || true' _ "$1" "$2"; }
  export PSQL_COMMANDE="docker exec -i alumni-db psql -U root -d alumni_db"
fi
charger() { echo "  · $1"; executer_sql "${@:2}" < "$dossier/$1"; }

if [ -n "${IMAGES_PRETES:-}" ]; then
  # Pile de démonstration : le conteneur « visuels » a déjà écrit les images et le SQL des photos libres.
  photos_libres="$IMAGES_PRETES/photos-libres.sql"
else
  echo "Images…"
  python "$dossier/generer-images.py" "$temporaire" > /dev/null
  # Données étendues : portraits illustrés, logos d'organismes et visuels d'événements supplémentaires.
  python "$dossier/generer-visuels.py" "$temporaire" "$dossier/visuels-etendus.json" > /dev/null
  # Portrait du compte principal de la démonstration.
  python "$dossier/generer-visuels.py" "$temporaire" "$dossier/visuels-compte-principal.json" > /dev/null
  # Logos des organismes ajoutés ensuite, et vrai logo de l'école (nom de fichier fixé dans donnees-demo-fonctions.sql).
  python "$dossier/generer-visuels.py" "$temporaire" "$dossier/visuels-logos-complements.json" > /dev/null
  cp "$dossier/logo-ept.jpg" "$temporaire/35da4dd0-04b7-5395-adbb-9bd1177610c3.jpg"
  # Photos de profil : visages générés par IA (personnes qui n'existent pas), voir preparer-visages.py.
  python "$dossier/poser-visages.py" "$temporaire" > /dev/null
  # Photos libres de droits (Wikimedia Commons) : remplacent les visuels dessinés des événements et illustrent
  # publications et articles. Écrit aussi photos-libres.sql, qui les rattache en base.
  python "$dossier/telecharger-photos.py" "$temporaire" > /dev/null
  mkdir -p "$temporaire/evenements" "$temporaire/publications"
  tar -C "$temporaire" --exclude=photos-libres.sql -cf - . | deposer_fichiers
  photos_libres="$temporaire/photos-libres.sql"
fi

echo "Données…"
charger donnees-demo.sql -v compte_modele="$compte_modele"
charger donnees-demo-etendues.sql -v compte_modele="$compte_modele"
# Compte principal de la démonstration (Ibrahima Faye) : profil complet, compétences, langues.
charger donnees-demo-compte-principal.sql -v compte_modele="$compte_modele"
charger donnees-demo-temoignages.sql
# Statistiques d'insertion : situations fictives des alumni de démonstration, avec leur historique.
charger donnees-demo-insertion.sql
# Fil d'actualité : publications, annonces, appels à projets, commentaires et « J'aime » des membres ci-dessus.
charger donnees-demo-publications.sql
# Articles de fond et leur publication porteuse dans le fil.
charger donnees-demo-articles.sql
# Messagerie : communautés de ville, de secteur et d'intérêt, groupes privés, conversations directes. Le compte modèle
# y est invité (quelques communautés, deux groupes, des messages non lus). Les communautés de promo sont créées avant
# (dans la pile de démonstration, l'API a démarré avant l'arrivée des membres).
charger donnees-demo-communautes.sql
charger donnees-demo-messagerie.sql -v compte_modele="$compte_modele"
# Images des publications et des événements (rejouable : seuls ceux sans image sont complétés).
echo "  · photos-libres.sql"
executer_sql < "$photos_libres"

# Module stages : PDF de démonstration (CV, conventions signées, rapports) puis données (offres, stages…).
pdfs="$temporaire/pdf"
mkdir -p "$pdfs/documents/cv" "$pdfs/documents/conventions" "$pdfs/documents/rapports"
contenu_pdf() {
  printf '%%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n'
  printf '3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 595 842]/Contents 4 0 R/Resources<</Font<</F1 5 0 R>>>>>>endobj\n'
  printf '4 0 obj<</Length 60>>stream\nBT /F1 18 Tf 60 760 Td (%s) Tj ET\nendstream endobj\n' "$1"
  printf '5 0 obj<</Type/Font/Subtype/Type1/BaseFont/Helvetica>>endobj\ntrailer<</Root 1 0 R>>\n%%%%EOF\n'
}
for n in 101 102 103 104 105 106 107 108 109; do contenu_pdf "CV de demonstration" > "$pdfs/documents/cv/f0000000-0000-4000-8000-000000000$n.pdf"; done
for n in 301 302 303; do contenu_pdf "Convention de stage signee - demonstration" > "$pdfs/documents/conventions/f0000000-0000-4000-8000-000000000$n.pdf"; done
for n in 501 503; do contenu_pdf "Rapport de stage - demonstration" > "$pdfs/documents/rapports/f0000000-0000-4000-8000-000000000$n.pdf"; done
tar -C "$pdfs" -cf - . | deposer_fichiers
charger donnees-demo-stages.sql
# Enquêtes : questionnaires, campagnes dans tous les statuts, invitations, réponses, relances et notifications.
charger donnees-demo-enquetes.sql

# Offres d'emploi : organismes manquants, puis offres gérées et relayées, candidatures, CV et signalements.
charger donnees-demo-emploi-organismes.sql -v compte_modele="$compte_modele"
node "$dossier/generer-sql-emploi.mjs" "$temporaire/emploi" "$compte_modele"
echo "  · offres d'emploi (généré)"
executer_sql < "$temporaire/emploi/donnees.sql"
tar -C "$temporaire/emploi/fichiers" -cf - . | deposer_fichiers

# Mobilités : offres des établissements partenaires, candidatures, mobilités sortantes et entrantes, historique.
charger donnees-demo-mobilites.sql
# Partenariats : conventions-cadres et accords de stage ou de mobilité dans tous les statuts, historique.
charger donnees-demo-partenariats.sql
# Compétences et langues de tous les membres, modération (signalements, blocages), journal de l'administration.
charger donnees-demo-profils.sql
charger donnees-demo-moderation.sql
# Fiches de poste des offres de stage, historique des imports de CV, ciblage par filière d'une enquête.
charger donnees-demo-complements.sql
# Tous les statuts possibles : stages (offres refusées, stages annulés, déclarations…), programmes de mentorat,
# séances annulées, événements annulés, comptes suspendus, accord résilié, convention et mobilité annulées.
charger donnees-demo-statuts.sql
# Fonctions sans données jusqu'ici : fiches des organismes, équipe d'administration, journal, liens dans le fil,
# pièces jointes de la messagerie, images des offres de stage, notifications de chaque type…
charger donnees-demo-fonctions.sql
# Photos de profil (visages générés, fichiers posés par poser-visages.py), une fois tous les membres créés.
charger donnees-demo-visages.sql

# PDF de toutes les pièces jointes déclarées ci-dessus (offres, candidatures, accords, conventions).
echo "  · pièces jointes (PDF)"
executer_sql -At -F $'\t' > "$temporaire/pieces.tsv" <<'SQL'
select 'documents/offres', nom_stocke, nom_fichier from piece_jointe_offre where id::text like 'd3%'
union all select 'documents/cv', cv, nom_cv from candidature where id::text like 'd3%'
union all select 'documents/conventions', scan, scan_nom_original from convention_stage where id::text like 'd3%' and scan is not null
union all select 'documents/rapports', fichier, nom_original from rapport_stage where id::text like 'd3%' and fichier is not null
union all select 'documents/mobilites/offres', nom_stocke, nom_fichier from piece_jointe_offre_mobilite where id::text like 'd3%'
union all select 'documents/mobilites/candidatures', nom_stocke, nom_fichier from piece_candidature_mobilite where id::text like 'd3%'
union all select 'documents/partenariats/accords', nom_stocke, nom_fichier from piece_accord where id::text like 'd3%'
union all select 'documents/partenariats/conventions', nom_stocke, nom_fichier from piece_convention_partenariat where id::text like 'd3%'
union all select 'messagerie', piece_jointe_fichier, piece_jointe_nom from messages where id::text like 'd3%' and piece_jointe_type = 'application/pdf';
SQL
mkdir -p "$temporaire/pieces"
node "$dossier/generer-pdf-pieces.mjs" "$temporaire/pieces" < "$temporaire/pieces.tsv" > /dev/null
tar -C "$temporaire/pieces" -cf - . | deposer_fichiers

# Images reprises de photos d'événements déjà déposées : images des offres de stage, photos jointes aux messages.
echo "  · images des offres et des messages"
executer_sql -At -F $'\t' > "$temporaire/copies.tsv" <<'SQL'
select 'evenements/' || split_part(url_image, '/', 4), 'offres/' || split_part(url_image, '/', 4)
from offre_stage where url_image like '/api/offre-images/%'
union all
select 'evenements/' || split_part(e.url_image, '/', 4), 'messagerie/' || m.piece_jointe_fichier
from (select piece_jointe_fichier, row_number() over (order by id) as rang from messages
      where id::text like 'd3%' and piece_jointe_type like 'image/%') m
join (select url_image, row_number() over (order by md5(url_image)) as rang from evenements
      where url_image like '/api/evenement-images/%') e on e.rang = m.rang;
SQL
while IFS=$'\t' read -r source cible; do
  [ -n "$source" ] && copier_fichier "$source" "$cible"
done < "$temporaire/copies.tsv"

echo "Données de démonstration chargées."
