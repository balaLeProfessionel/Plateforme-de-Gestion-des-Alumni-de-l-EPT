<#
.SYNOPSIS
  Pile de démonstration EPT Alumni, isolée de la pile de développement.

.DESCRIPTION
  .\demo\demo.ps1                 Repart de zéro : supprime la pile de démo, la reconstruit et charge les données.
  .\demo\demo.ps1 demarrer        Relance la pile de démo en gardant ses données.
  .\demo\demo.ps1 arreter         Arrête la pile de démo (les données sont gardées).
  .\demo\demo.ps1 supprimer       Supprime la pile de démo et ses données.
  .\demo\demo.ps1 bilan           Volume par table et tables encore vides.
  .\demo\demo.ps1 journaux        Journaux de l'API de démo.

  Site : http://localhost:4300 — comptes et mot de passe : demo/README.md.
#>
param(
  [ValidateSet('reinitialiser', 'demarrer', 'arreter', 'supprimer', 'bilan', 'journaux')]
  [string]$Action = 'reinitialiser'
)
$ErrorActionPreference = 'Stop'
$racine = Split-Path -Parent $PSScriptRoot
Set-Location $racine

$arguments = @('compose', '-p', 'alumni-demo', '-f', 'docker-compose.prod.yml', '-f', 'demo/docker-compose.demo.yml')
# Le .env du projet (licence PrimeNG, client Google…) est lu s'il existe ; demo/demo.env l'emporte sur lui.
if (Test-Path '.env') { $arguments += @('--env-file', '.env') }
$arguments += @('--env-file', 'demo/demo.env')

function Invoke-Docker {
  param([string[]]$Commande)
  # docker écrit sa progression sur la sortie d'erreur : sous PowerShell 5.1, avec « Stop », ce serait une erreur.
  $ErrorActionPreference = 'Continue'
  & docker @Commande
  if ($LASTEXITCODE -ne 0) { throw "Échec de : docker $($Commande -join ' ')" }
}
function Invoke-Compose { param([string[]]$Commande) Invoke-Docker ($arguments + $Commande) }

# Les deux piles ne tiennent pas ensemble dans la mémoire de Docker (4 Go par défaut avec WSL) : la pile de
# développement est arrêtée, ses conteneurs et ses données restent intacts.
function Stop-PileDeveloppement {
  $ErrorActionPreference = 'Continue'
  $actifs = docker ps --format '{{.Names}}' | Where-Object { $_ -in @('alumni-frontend', 'alumni-api', 'alumni-db') }
  if ($actifs) {
    Write-Host "Arrêt de la pile de développement (données gardées) : $($actifs -join ', ')" -ForegroundColor Yellow
    Invoke-Docker (@('stop') + $actifs) | Out-Null
  }
}

function Show-Comptes {
  $reglages = @{}
  Get-Content 'demo/demo.env' | Where-Object { $_ -match '^\s*([A-Z_]+)=(.*)$' } | ForEach-Object {
    $reglages[$Matches[1]] = $Matches[2]
  }
  Write-Host ''
  Write-Host "Démo prête : http://localhost:$($reglages['PROD_WEB_PORT'])" -ForegroundColor Green
  Write-Host "Mot de passe de tous les comptes : $($reglages['DEMO_MOT_DE_PASSE'])"
  Write-Host '  Alumni (compte principal) : ibrahima.faye93@gmail.com'
  Write-Host '  Administration EPT        : mamediarra.ndour@ept.sn'
  Write-Host '  Étudiante (DIC3)          : aida.sene@ept.edu.sn'
  Write-Host '  Personnel                 : obadji@ept.sn'
  Write-Host '  Organisme recruteur       : recrutement@dakarcloud.sn'
  Write-Host '  Établissement partenaire  : relations.internationales@iesp-paris.fr'
  Write-Host '  Visiteur                  : claire.dubois@orange.fr'
  Write-Host 'Liste complète : demo/README.md. Pile de développement : docker compose up --watch'
}

$ErrorActionPreference = 'Continue'
docker info *> $null
$ErrorActionPreference = 'Stop'
if ($LASTEXITCODE -ne 0) { throw 'Docker ne répond pas : lancer Docker Desktop puis réessayer.' }

switch ($Action) {
  'reinitialiser' {
    Stop-PileDeveloppement
    Write-Host 'Suppression de la pile de démo et de ses données…' -ForegroundColor Cyan
    Invoke-Compose @('--profile', 'chargeur', 'down', '--volumes', '--remove-orphans')
    Write-Host 'Construction et démarrage (base, API, site) : quelques minutes la première fois…' -ForegroundColor Cyan
    Invoke-Compose @('up', '-d', '--build', 'db', 'api', 'web')
    Write-Host 'Chargement des données de démonstration…' -ForegroundColor Cyan
    Invoke-Compose @('--profile', 'chargeur', 'build', 'visuels', 'chargeur')
    Invoke-Compose @('--profile', 'chargeur', 'run', '--rm', 'visuels')
    Invoke-Compose @('--profile', 'chargeur', 'run', '--rm', '--no-deps', 'chargeur')
    # L'API range chaque membre dans ses communautés automatiques (promo, filière) au démarrage : on la redémarre
    # maintenant que les membres sont là, puis on pose la photo des communautés qu'elle vient de créer.
    Write-Host 'Redémarrage de l’API (communautés de promo et de filière)…' -ForegroundColor Cyan
    Invoke-Compose @('restart', 'api')
    Invoke-Compose @('--profile', 'chargeur', 'run', '--rm', '--no-deps', 'chargeur', 'bash', '/demo/chargeur/apres-redemarrage.sh')
    Show-Comptes
  }
  'demarrer' { Stop-PileDeveloppement; Invoke-Compose @('up', '-d', 'db', 'api', 'web'); Show-Comptes }
  'arreter' { Invoke-Compose @('stop') }
  'supprimer' { Invoke-Compose @('--profile', 'chargeur', 'down', '--volumes', '--remove-orphans') }
  'bilan' { Invoke-Compose @('--profile', 'chargeur', 'run', '--rm', '--no-deps', 'chargeur', 'bash', '/demo/chargeur/bilan.sh') }
  'journaux' { Invoke-Compose @('logs', '-f', 'api') }
}
