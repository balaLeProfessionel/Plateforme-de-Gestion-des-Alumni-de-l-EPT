#!/usr/bin/env bash
# Bilan de la base de démonstration : volume par table et tables restées vides.
# Une table vide signale souvent un module de l'application qui n'a pas encore ses données de démonstration.
set -euo pipefail

# Tables techniques qu'il est normal de laisser vides (codes de vérification, jetons de session).
techniques="'code_verification','code_reinitialisation_mot_de_passe','refresh_token'"

psql -At -F ' ' <<SQL > /tmp/volumes.txt
select format('select %L, count(*) from %I', tablename, tablename) from pg_tables
where schemaname = 'public' and tablename not in ($techniques)
\gexec
SQL

echo
echo "Volume par table :"
sort -k2 -n -r /tmp/volumes.txt | awk '$2 > 0 { printf "  %-40s %6d\n", $1, $2 }'
vides="$(awk '$2 == 0 { print "  - " $1 }' /tmp/volumes.txt | sort)"
if [ -n "$vides" ]; then
  echo
  echo "Tables encore vides (à compléter dans scripts/donnees-demo) :"
  echo "$vides"
else
  echo
  echo "Aucune table vide (hors tables techniques)."
fi
