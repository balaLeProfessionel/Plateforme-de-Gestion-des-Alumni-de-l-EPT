"""Prépare, une fois pour toutes, les photos de profil des membres de démonstration (outil de maintenance).

Les visages sont des personnes qui n'existent pas : images générées par IA du jeu de données SFHQ-T2I
(David Beniaguev, licence MIT, https://github.com/SelfishGene/SFHQ-T2I-dataset), échantillon
« small-sample » publié sur Hugging Face (bitmind/SyntheticFacesHighQuality-T2I). Les portraits retenus ont été
choisis à la main (adultes, cadrage de portrait) et classés par sexe et tranche d'âge.

Ce script écrit, dans scripts/donnees-demo :
- visages/<code>.jpg : chaque visage retenu, recadré en carré de 480 px ;
- visages.json : le visage attribué à chaque membre et le nom de fichier sous lequel il est servi ;
- donnees-demo-visages.sql : rattache ces photos aux membres.
Le nom de fichier est un UUID tiré du membre et du visage : l'API sert les photos comme immuables (cache d'un an),
un visage changé doit donc toujours porter un nouveau nom.
Les trois sont committés : le chargement de la démo (poser-visages.py) n'a besoin d'aucun téléchargement.

Usage : python preparer-visages.py <images-sfhq> <index.tsv> visages-selection.txt <membres.tsv>
  index.tsv : « rang<TAB>nom de fichier » des images triées par nom.
  membres.tsv : id, prénom, nom, rôle, année de sortie, fichier photo actuel (export de la base de démo).
"""
import hashlib
import json
import sys
import uuid
from pathlib import Path

from PIL import Image, ImageOps

ICI = Path(__file__).parent
COTE = 480
ESPACE = uuid.UUID('3c9f4b2e-6a1d-4e8f-b5c7-2d0a9e1f7b64')

# Comptes mis en avant dans la vidéo : visage choisi à la main (index de planche).
FIXES = {
    'd3000000-0000-4000-8000-000000000001': 1263,  # Ibrahima Faye, compte principal
    'f7de9858-2346-53fe-a544-d2cc267a6f17': 413,   # Mame Diarra Ndour, administration
    '5caabf0a-289b-50a6-b714-75d251427d31': 1433,  # Aïda Sène, étudiante DIC3
    '8bc22c03-0373-5d99-a18d-1e1c2d71578c': 871,   # Ousmane Badji, chef de département
}
# Membres sans portrait dessiné (sexe tiré du prénom).
PRENOMS_FEMININS = {'Mame Diarra', 'Arame', 'Binta', 'Mariama', 'Aminata', 'Aïssatou', 'Coumba', 'Dieynaba', 'Awa',
                    'Aya', 'Inès'}
# Prénoms mixtes que donnees-demo-insertion.sql classe féminins (colonne genre, affichée par les statistiques) :
# la photo suit ce genre, même si le portrait dessiné était masculin.
PRENOMS_FEMININS_INSERTION = {'Adama', 'Yacine'}
# Repli quand une tranche d'âge est épuisée.
REPLIS = {'J': 'JAS', 'A': 'AJS', 'S': 'SA'}


def tranche(role, sortie):
    if role == 'ETUDIANT':
        return 'J'
    if role == 'ALUMNI' and sortie:
        return 'J' if int(sortie) >= 2017 else 'A' if int(sortie) >= 2006 else 'S'
    return 'A'


def recadrer(source):
    image = ImageOps.exif_transpose(Image.open(source)).convert('RGB')
    cote = int(min(image.size) * 0.82)
    gauche = (image.width - cote) // 2
    haut = max(0, int((image.height - cote) * 0.35))
    return image.crop((gauche, haut, gauche + cote, haut + cote)).resize((COTE, COTE), Image.LANCZOS)


def main():
    images, index, selection, membres = map(Path, sys.argv[1:5])
    noms = dict(l.split('\t') for l in index.read_text(encoding='utf-8').splitlines() if l.strip())
    libres = {}  # (sexe, tranche) -> [index…]
    sexe_de = {}
    for ligne in selection.read_text(encoding='utf-8').splitlines():
        if not ligne.strip() or ligne.startswith('#'):
            continue
        sexe, t, *numeros = ligne.split()
        libres[(sexe, t)] = [int(n) for n in numeros]
        sexe_de.update({int(n): sexe for n in numeros})

    portraits = json.loads((ICI / 'visuels-etendus.json').read_text(encoding='utf-8'))['portraits']
    feminin = {p['id']: p['feminin'] for p in portraits}
    feminin['d3000000-0000-4000-8000-000000000001'] = False

    lignes = [l.split('\t') for l in membres.read_text(encoding='utf-8').splitlines() if l.strip()]
    # Priorité : comptes fixés, puis membres qui avaient déjà un portrait (tous doivent passer à la photo),
    # puis les autres tant qu'il reste des visages. Ordre stable (hachage de l'identifiant).
    def rang(l):
        return (0 if l[0] in FIXES else 1 if l[5] else 2, hashlib.md5(l[0].encode()).hexdigest())

    for n in FIXES.values():
        for liste in libres.values():
            if n in liste:
                liste.remove(n)

    (ICI / 'visages').mkdir(exist_ok=True)
    attributions, sql = [], []
    for ident, prenom, nom, role, sortie, fichier in sorted(lignes, key=rang):
        sexe = 'F' if prenom in PRENOMS_FEMININS_INSERTION or feminin.get(ident, prenom in PRENOMS_FEMININS) else 'H'
        numero = FIXES.get(ident)
        if numero is None:
            for t in REPLIS[tranche(role, sortie)]:
                if libres.get((sexe, t)):
                    numero = libres[(sexe, t)].pop(0)
                    break
        if numero is None:
            continue  # plus de visage : le membre reste sans photo, comme beaucoup de vrais comptes
        code = f'{sexe_de[numero].lower()}{numero:04d}'
        recadrer(images / noms[str(numero)]).save(ICI / 'visages' / f'{code}.jpg', 'JPEG', quality=84, optimize=True)
        fichier = f"{uuid.uuid5(ESPACE, f'{ident}/{code}')}.jpg"
        sql.append(f"update utilisateur set url_photo = '/api/photos/{fichier}' where id = '{ident}';")
        attributions.append({'id': ident, 'membre': f'{prenom} {nom}', 'fichier': fichier, 'visage': f'{code}.jpg'})

    (ICI / 'visages.json').write_text(json.dumps(attributions, ensure_ascii=False, indent=1) + '\n', encoding='utf-8')
    (ICI / 'donnees-demo-visages.sql').write_text(
        '-- Photos de profil des membres : visages générés, fichiers posés par poser-visages.py.\n'
        '-- Généré par preparer-visages.py : ne pas modifier à la main.\n'
        + '\n'.join(sql) + '\n', encoding='utf-8')
    print(len(attributions), 'membres avec photo')


if __name__ == '__main__':
    main()
