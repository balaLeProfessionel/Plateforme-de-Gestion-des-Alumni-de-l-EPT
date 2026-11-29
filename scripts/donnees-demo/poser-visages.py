"""Pose les photos de profil des membres de démonstration (visages générés par IA, voir preparer-visages.py).

Copie visages/<visage> sous le nom de fichier photo de chaque membre (visages.json), à exécuter après
generer-visuels.py : la photo remplace le portrait dessiné. Les membres qui n'avaient pas de photo la reçoivent en
base avec donnees-demo-visages.sql.
Usage : python poser-visages.py <dossier-de-sortie>
"""
import json
import shutil
import sys
from pathlib import Path

ICI = Path(__file__).parent
sortie = Path(sys.argv[1])
attributions = json.loads((ICI / 'visages.json').read_text(encoding='utf-8'))
for a in attributions:
    shutil.copyfile(ICI / 'visages' / a['visage'], sortie / a['fichier'])
print(len(attributions), 'photos de profil')
