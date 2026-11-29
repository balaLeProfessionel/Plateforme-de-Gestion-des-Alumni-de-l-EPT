#!/usr/bin/env bash
# Exécuté dans le conteneur « chargeur » après le redémarrage de l'API (voir demo.ps1 / demo.sh).
# Au démarrage, l'API range chaque membre dans ses communautés automatiques et crée les communautés de filière et de
# promo × filière. On attend qu'elle réponde et que ces communautés existent, puis on leur pose leur photo en
# rejouant le SQL des photos libres (rejouable : seules les conversations sans photo sont complétées).
set -euo pipefail

for i in $(seq 1 120); do
  (exec 3<>"/dev/tcp/$API_HOTE/$API_PORT") 2>/dev/null && break
  [ "$i" = 120 ] && { echo "L'API ne répond pas après son redémarrage : voir « demo.ps1 journaux »." >&2; exit 1; }
  sleep 3
done
# L'API crée les communautés membre après membre : on attend que leur nombre ne bouge plus pendant une dizaine de
# secondes (au plus trois minutes).
precedent=-1; stable=0
for i in $(seq 1 90); do
  nombre="$(psql -Atc "select count(*) from conversations where categorie is not null")"
  if [ "$nombre" = "$precedent" ]; then stable=$((stable + 1)); else stable=0; fi
  [ "$stable" -ge 5 ] && [ "$(psql -Atc "select count(*) from conversations where categorie = 'FILIERE'")" -gt 0 ] && break
  precedent="$nombre"
  sleep 2
done
psql -q -v ON_ERROR_STOP=1 < "$DOSSIER_CHARGEMENT/photos-libres.sql"
echo "Communautés : $(psql -Atc "select count(*) from conversations where categorie is not null"), dont $(psql -Atc "select count(*) from conversations where categorie is not null and url_photo is not null") avec photo."
