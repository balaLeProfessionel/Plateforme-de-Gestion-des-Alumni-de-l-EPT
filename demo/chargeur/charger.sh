#!/usr/bin/env bash
# Exécuté dans le conteneur « chargeur » de la pile de démonstration (voir demo/docker-compose.demo.yml), après le
# conteneur « visuels » qui a déjà écrit les images.
# 1. attend que l'API ait démarré (c'est elle qui crée les tables : ddl-auto=update) ;
# 2. charge toutes les données de démonstration (scripts/donnees-demo/charger.sh) ;
# 3. donne à tous les comptes de démonstration le mot de passe de demo/demo.env ;
# 4. remplace les adresses internes par des adresses e-mail réalistes ;
# 5. affiche le bilan : volume par table, tables restées vides.
set -euo pipefail

echo "Attente de l'API…"
# Le port de l'API ne s'ouvre qu'une fois le schéma créé et l'application démarrée.
for i in $(seq 1 180); do
  (exec 3<>"/dev/tcp/$API_HOTE/$API_PORT") 2>/dev/null && break
  [ "$i" = 180 ] && { echo "L'API ne répond pas après 15 minutes : voir « demo.ps1 journaux »." >&2; exit 1; }
  sleep 5
done
# Les filières sont créées par l'API au démarrage : les données en dépendent.
for i in $(seq 1 60); do
  [ "$(psql -Atc "select count(*) from filiere" 2>/dev/null || echo 0)" -gt 0 ] && break
  [ "$i" = 60 ] && { echo "Tables absentes : l'API n'a pas créé le schéma." >&2; exit 1; }
  sleep 2
done
echo "API prête."

DOSSIER_FICHIERS=/data/alumni/photos IMAGES_PRETES="$DOSSIER_CHARGEMENT" bash /donnees/charger.sh "$DEMO_COMPTE_PRINCIPAL"

echo "Mots de passe des comptes de démonstration…"
psql -q -v ON_ERROR_STOP=1 -v mdp="$DEMO_MOT_DE_PASSE" <<'SQL'
create extension if not exists pgcrypto;
-- Un seul hachage BCrypt ($2a$, accepté par Spring Security) pour tous les comptes de démonstration.
with h as (select crypt(:'mdp', gen_salt('bf', 10)) as hachage)
update utilisateur set password = (select hachage from h), mot_de_passe_defini = true, doit_changer_mot_de_passe = false
where email like '%@demo.ept-alumni.invalid';
SQL

# En dernier : adresses e-mail réalistes (Gmail, adresse de l'école, domaine des entreprises…). Les scripts de
# données retrouvent les membres par leur adresse interne, d'où cette étape après tous les autres modules.
echo "Adresses e-mail réalistes…"
psql -q -v ON_ERROR_STOP=1 < /donnees/donnees-demo-adresses-realistes.sql

bash /demo/chargeur/bilan.sh
