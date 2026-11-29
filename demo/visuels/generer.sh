#!/usr/bin/env bash
# Exécuté dans le conteneur « visuels » avant le chargeur : écrit toutes les images de démonstration dans le volume
# des fichiers de l'API, et le SQL qui rattache les photos libres dans $DOSSIER_CHARGEMENT (lu par le chargeur).
set -euo pipefail
sortie="$(mktemp -d)"
trap 'rm -rf "$sortie"' EXIT
cd /donnees

echo "Portraits, logos et visuels d'événements…"
python generer-images.py "$sortie" > /dev/null
python generer-visuels.py "$sortie" visuels-etendus.json > /dev/null
python generer-visuels.py "$sortie" visuels-compte-principal.json > /dev/null
# Logos des organismes ajoutés ensuite (offres d'emploi, partenaires…), et vrai logo de l'école.
python generer-visuels.py "$sortie" visuels-logos-complements.json > /dev/null
cp logo-ept.jpg "$sortie/35da4dd0-04b7-5395-adbb-9bd1177610c3.jpg"
echo "Photos de profil (visages générés)…"
python poser-visages.py "$sortie"
echo "Photos libres de droits (cache : scripts/donnees-demo/.cache-photos)…"
python telecharger-photos.py "$sortie" > /dev/null

mkdir -p "$DOSSIER_CHARGEMENT" /data/alumni/photos
mv "$sortie/photos-libres.sql" "$DOSSIER_CHARGEMENT/photos-libres.sql"
cp -r "$sortie/." /data/alumni/photos/
echo "Images prêtes : $(find "$sortie" -type f | wc -l) fichiers."
