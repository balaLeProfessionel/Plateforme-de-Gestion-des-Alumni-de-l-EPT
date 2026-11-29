#!/usr/bin/env bash
# Pile de démonstration EPT Alumni, isolée de la pile de développement (même rôle que demo.ps1).
#   demo/demo.sh                 Repart de zéro : supprime la pile de démo, la reconstruit et charge les données.
#   demo/demo.sh demarrer        Relance la pile de démo en gardant ses données.
#   demo/demo.sh arreter         Arrête la pile de démo (les données sont gardées).
#   demo/demo.sh supprimer       Supprime la pile de démo et ses données.
#   demo/demo.sh bilan           Volume par table et tables encore vides.
#   demo/demo.sh journaux        Journaux de l'API de démo.
set -euo pipefail
cd "$(dirname "$0")/.."

arguments=(-p alumni-demo -f docker-compose.prod.yml -f demo/docker-compose.demo.yml)
# Le .env du projet (licence PrimeNG, client Google…) est lu s'il existe ; demo/demo.env l'emporte sur lui.
[ -f .env ] && arguments+=(--env-file .env)
arguments+=(--env-file demo/demo.env)
compose() { docker compose "${arguments[@]}" "$@"; }
reglage() { sed -n "s/^$1=//p" demo/demo.env | tr -d '\r'; }

# Les deux piles ne tiennent pas ensemble dans la mémoire de Docker (4 Go par défaut avec WSL) : la pile de
# développement est arrêtée, ses conteneurs et ses données restent intacts.
arreter_developpement() {
  local actifs
  actifs="$(docker ps --format '{{.Names}}' | grep -xE 'alumni-(frontend|api|db)' || true)"
  if [ -n "$actifs" ]; then
    echo "Arrêt de la pile de développement (données gardées) : $(echo $actifs)"
    docker stop $actifs > /dev/null
  fi
}

comptes() {
  echo
  echo "Démo prête : http://localhost:$(reglage PROD_WEB_PORT)"
  echo "Mot de passe de tous les comptes : $(reglage DEMO_MOT_DE_PASSE)"
  echo "  Alumni (compte principal) : ibrahima.faye93@gmail.com"
  echo "  Administration EPT        : mamediarra.ndour@ept.sn"
  echo "  Étudiante (DIC3)          : aida.sene@ept.edu.sn"
  echo "  Personnel                 : obadji@ept.sn"
  echo "  Organisme recruteur       : recrutement@dakarcloud.sn"
  echo "  Établissement partenaire  : relations.internationales@iesp-paris.fr"
  echo "  Visiteur                  : claire.dubois@orange.fr"
  echo "Liste complète : demo/README.md. Pile de développement : docker compose up --watch"
}

docker info > /dev/null 2>&1 || { echo "Docker ne répond pas : lancer Docker puis réessayer." >&2; exit 1; }

case "${1:-reinitialiser}" in
  reinitialiser)
    arreter_developpement
    echo "Suppression de la pile de démo et de ses données…"
    compose --profile chargeur down --volumes --remove-orphans
    echo "Construction et démarrage (base, API, site) : quelques minutes la première fois…"
    compose up -d --build db api web
    echo "Chargement des données de démonstration…"
    compose --profile chargeur build visuels chargeur
    compose --profile chargeur run --rm visuels
    compose --profile chargeur run --rm --no-deps chargeur
    # L'API range chaque membre dans ses communautés automatiques (promo, filière) au démarrage : on la redémarre
    # maintenant que les membres sont là, puis on pose la photo des communautés qu'elle vient de créer.
    echo "Redémarrage de l'API (communautés de promo et de filière)…"
    compose restart api
    MSYS_NO_PATHCONV=1 compose --profile chargeur run --rm --no-deps chargeur bash /demo/chargeur/apres-redemarrage.sh
    comptes ;;
  demarrer) arreter_developpement; compose up -d db api web; comptes ;;
  arreter) compose stop ;;
  supprimer) compose --profile chargeur down --volumes --remove-orphans ;;
  bilan) compose --profile chargeur run --rm --no-deps chargeur bash /demo/chargeur/bilan.sh ;;
  journaux) compose logs -f api ;;
  *) sed -n '2,8p' "$0"; exit 1 ;;
esac
