# Plan d'implémentation de la nouvelle page publique

Branche : `feat/landing-page` (créée depuis `develop`, commit `5e9abfb`).
Maquette validée : version 3, <https://claude.ai/artifact/PRcZt8B28qRMNK25tUU71G>.
Source de la maquette conservée dans le dépôt : `docs/maquettes/landing-page/maquette-v3.dc.html` (styles, textes et cadrages des photos à reprendre tels quels).

## 1. Objectif et périmètre

Remplacer le contenu de la page publique d'accueil (route `/`, composant `PageVitrine`) par la maquette validée.

Dans le périmètre :

- les sections de la page d'accueil ;
- l'en-tête et le pied de page publics, partagés avec `/recherche`, `/annuaire-diplomes` et les pages « pas encore disponible » ;
- les photos, la police de titre et les jetons de style propres à la vitrine ;
- les tests Vitest de la vitrine.

Hors périmètre : le backend (aucune route nouvelle), l'espace membre, la connexion et l'inscription, le contenu des pages `/recherche` et `/annuaire-diplomes` (seuls leur en-tête et leur pied changent).

## 2. Décisions à prendre avant de coder

| # | Question | Recommandation |
|---|---|---|
| 1 | L'en-tête actuel a deux barres, cinq menus déroulants (`MENUS_ENTETE`) et une recherche sur le site. La maquette montre une seule barre flottante avec cinq liens simples. | Suivre la maquette. Les rubriques « à venir » (stages, mobilités, conventions, offres, partenariats) passent dans le pied de page, la recherche sur le site devient une icône dans la barre. |
| 2 | La section actuelle « Rejoindre le réseau » (trois étapes d'adhésion) n'existe plus dans la maquette. | La remplacer par l'appel final de la maquette, en gardant la phrase sur les adresses officielles. Supprimer `ETAPES_ADHESION` : vérifié, seule la page d'accueil l'utilise. |
| 3 | La pellicule « promotions » demande une photo et une année par promotion. | Liste statique `PHOTOS_PROMOTIONS` dans `contenu-vitrine.ts`. Sans année confirmée, la légende n'affiche pas d'année. Sous quatre photos, la section ne s'affiche pas. |
| 4 | « Vous représentez un organisme » mène à `/inscription`. | Lien simple vers `/inscription` : vérifié, l'inscription ne lit aucun profil dans l'URL. Présélectionner le profil serait un ajout hors périmètre. |
| 5 | Les liens de l'école (LinkedIn, Facebook, YouTube, e-mail) ne figurent pas dans la maquette. | Les garder dans le pied de page (`LiensEcole`). |
| 6 | Les chiffres « 3 727 diplômés » et « 43 nationalités » sont provisoires. | Les garder avec la mention « provisoire » tant que l'école ne les a pas confirmés. Retirer « 200 fans » et « Offres d'emploi » de la page d'accueil. |

## 3. Préparation

1. Travailler dans le dossier `landing-page/` (worktree de la branche) puis `npm install` dans `frontend/`. La branche `feat/messagerie` reste intacte dans `projet-alumni/`.
2. **Police** : ajouter `Bricolage Grotesque` (graisses 500, 700, 800) au lien Google Fonts de `frontend/src/index.html`. Jeton `--ept-font-vitrine`, utilisé seulement par la vitrine ; l'espace membre garde Space Grotesk.
3. **Jetons** : réutiliser `--ept-primary` (#014365), `--ept-primary-dark` (#012E45), `--ept-primary-light`, `--ept-sky`, `--ept-text-secondary`, `--ept-border`. Ajouter dans `styles.scss` : `--ept-sky-pale` (#DCF2F9) et `--ept-ombre-vitrine`. L'or reste limité aux petites pastilles (point du bandeau, étiquette « Bientôt disponible »).
4. **Partiel partagé** `features/vitrine/_vitrine.scss` (`@use`) : mixins pour le conteneur centré, le rythme vertical des sections, la forme « arche », les boutons de la vitrine et l'anneau de focus. Chaque feuille de composant doit rester sous 6 kB (erreur de build à 8 kB).
5. **Responsive** : mobile d'abord, avec `@use 'responsive' as *;` et `a-partir-de(tablette | bureau | large)`. La maquette est écrite avec des `max-width` : inverser les règles à la reprise.

## 4. Photos

Dossier : `frontend/public/images/vitrine/`. Les fichiers actuels sont provisoires (`Downloads/ept images/site_ept`) et plusieurs ne font que 500 px de côté : demander les originaux à l'école avant la mise en ligne.

Règles :

- `NgOptimizedImage` (`ngSrc`, `width`, `height`) pour toutes les photos ; `priority` sur l'arche centrale de la bannière, chargement différé ailleurs ;
- un fichier par emplacement, exporté à deux fois la taille affichée, JPEG de 150 kB au plus ;
- cadrage par `object-position`, valeurs relevées dans la maquette ;
- texte alternatif décrivant la photo ; `alt=""` pour les photos décoratives (volets, pastille des diplômés, fond de l'appel final).

| N° | Section | Forme | Taille affichée (bureau) | Fichier provisoire |
|---|---|---|---|---|
| 01 | Bannière, gauche | Arche 3:5 | 180 × 300 | `c7.jpg` |
| 02 | Bannière, centre | Arche 3:5,5 | 235 × 430 | `etudiante.jpg` |
| 03 | Bannière, droite | Arche 3:4,4 | 180 × 265 | `wa-sept.jpg` |
| 04 | Campus | Carré arrondi | 560 × 560 | `c4.jpg` (trop petite) |
| 05 | Campus | Cercle | 270 × 270 | `c5811.jpg` |
| 06 à 09 | Volets de la plateforme | Vertical, 580 de haut | jusqu'à 760 × 580 | `c04`, `c0714`, `c5811`, `rose` |
| 10 à 16 | Pellicule des promotions | Arches 3:4 et cadres 1:1, 4:3 | 400 à 460 de haut | à remplacer par de vraies photos de promotion |
| 17 | Témoignage | Arche 3:4 | 380 × 505 | photo fournie avec le témoignage |
| 18 | Appel final | Fond pleine largeur | 1380 × 520 | `accueil.jpg` |
| 19 à 21 | Par où commencer | Cercle | 112 × 112 | `c8`, `wa-sept`, `c0714` |
| Logo | En-tête, pied | Rond | 46 × 46 | `logo-ept.png` (déjà présent) |

## 5. Composants

Tous dans `frontend/src/app/features/vitrine/`. Un composant par section, sans `standalone: true` ni `changeDetection`, signaux pour l'état, `host` pour les écouteurs.

| Composant | État | Contenu et comportement |
|---|---|---|
| `entete-vitrine` | refonte | Barre flottante collante (logo, cinq liens, « Se connecter », « Créer mon compte »). Bouton « Menu » sous le palier bureau, avec `aria-expanded`, fermeture par Échap et au clic extérieur (logique existante à conserver). Lien d'évitement conservé. |
| `banniere-vitrine` | refonte | `h1`, texte, liens « Rechercher un diplômé » (annuaire) et « Créer mon compte », trois arches, pastille de la devise (SVG), pastille des diplômés. |
| `bandeau-devise` | nouveau | Bandeau défilant « Sagesse, Devoir, Depuis 1973, École Polytechnique de Thiès », en CSS seul, `aria-hidden`. |
| `campus-vitrine` | nouveau | Titre, texte, trois repères (promotion, filière, comptes vérifiés), collage de deux photos, étiquette « Thiès, Sénégal ». |
| `fonctionnalites-vitrine` | refonte | Quatre volets photo. Signal `voletActif` ; un volet s'ouvre au survol, au clic et dès que le focus entre dedans (`focusin`). Chaque volet est un `<button>` avec `aria-expanded` ; pas d'`inert`, pour que chaque lien reste atteignable au clavier. Sous le palier bureau, les volets s'empilent. |
| `profils-vitrine` | nouveau | « Par où commencer ? » : trois liens (diplômé vers `/inscription`, étudiant vers `/connexion`, organisme vers `/inscription`). |
| `promotions-vitrine` | nouveau | Pellicule horizontale (`role="region"`, focus clavier, deux boutons fléchés qui appellent `scrollBy`), puis les chiffres. |
| `actualites-vitrine` | refonte | Trois cartes dont la date est le visuel. Données inchangées : `ContenuPublicService.prochainsEvenements()`. Section masquée s'il n'y a aucun événement, `aria-busy` pendant le chargement. `VisuelEvenement` n'est plus utilisé ici. |
| `temoignages-vitrine` | refonte | Portrait en arche et citation dans un cadre bleu clair. Données inchangées : `ContenuPublicService.temoignages()`. Section absente sans témoignage en base. Défilement manuel conservé s'il y en a plusieurs. |
| `appel-final` | nouveau | Photo de fond, titre, phrase sur les adresses officielles, deux boutons. |
| `pied-vitrine` | refonte | Quatre colonnes, liens de l'école, rubriques à venir, devise en grandes lettres (`aria-hidden`). |
| `chiffres-vitrine` | supprimé | Les chiffres passent dans `promotions-vitrine`. |

`page-vitrine.html` devient : en-tête, `<main id="contenu">` avec bannière, bandeau, campus, fonctionnalités, profils, promotions, actualités, témoignages, appel final, puis pied.

### Détails à ne pas manquer

- **Recherche de la bannière** : Signal Form à un champ ; à l'envoi, `router.navigate(['/annuaire-diplomes'], { queryParams: { recherche } })`. C'est le paramètre déjà lu par `RechercheDiplomes`. Sous trois lettres, on navigue sans paramètre.
- **Ancres** : `PageVitrine` décale le défilement de la hauteur de `.barre-principale`. Ce sélecteur disparaît : le remplacer par celui de la nouvelle barre, plus sa marge haute.
- **Chiffres** : `CHIFFRES_CLES` est aussi lu par la page de connexion. Ne pas changer sa forme ; filtrer côté vitrine, ou ajouter une constante dédiée à l'accueil.
- **Contenu** : textes, cadrages et listes dans `contenu-vitrine.ts` (`FONCTIONNALITES` gagne une image et perd son icône, nouvelles constantes `PROFILS_VITRINE`, `PHOTOS_PROMOTIONS`, `REPERES_CAMPUS`). `MENUS_ENTETE` est remplacé selon la décision 1.
- **Liens** : tous en `routerLink`. Mentorat et « Tous les événements » mènent à des pages qui demandent une connexion ; le dire dans le libellé accessible.
- **Rien d'inventé** : pas d'événement ni de témoignage d'exemple dans le code ; ils viennent de l'API ou la section disparaît.

## 6. Mouvement

- Entrée de la bannière (arches qui montent, pastilles qui se posent), bandeau défilant, rotation de la devise, ouverture des volets : en CSS seulement, sans bibliothèque.
- Tout est coupé sous `prefers-reduced-motion: reduce`.
- La page est complète sans animation : aucun contenu ne dépend d'un effet pour apparaître.

## 7. Accessibilité (WCAG 2.2 AA, AXE)

- Un seul `h1` ; un `h2` par section, relié par `aria-labelledby`.
- Contrastes à vérifier : texte secondaire sur `--ept-sky-pale`, bleu ciel sur bleu foncé, étiquette « Bientôt disponible », texte blanc sur les photos (voile dégradé obligatoire).
- Focus visible sur chaque lien, bouton, volet et sur la pellicule ; anneau bleu foncé sur fond clair, bleu ciel sur fond foncé.
- Cibles tactiles de 44 px au moins.
- Vérifier la liste de `.claude/skills/ept-angular/references/accessibilite.md`.

## 8. Tests

`page-vitrine.spec.ts` contient 14 tests, dont plusieurs décrivent l'ancienne structure. À réécrire ou supprimer :

- « organise l'en-tête en deux barres », « ouvre une seule liste déroulante à la fois », « annonce ce qui n'est pas encore disponible » (selon la décision 1) ;
- « garde le libellé de la bannière » (nouveau titre) ;
- « donne une icône et un lien utile à chaque fonctionnalité », « présente les chiffres clés, les fonctionnalités et les étapes » ;
- « suit l'ordre voulu de la page » (nouvel ordre des sections).

À ajouter :

- la recherche de la bannière navigue vers `/annuaire-diplomes` avec le bon paramètre ;
- un seul volet ouvert à la fois, `aria-expanded` à jour ;
- les flèches de la pellicule appellent `scrollBy` ;
- le menu mobile s'ouvre, se ferme avec Échap et rend le focus ;
- actualités et témoignages disparaissent quand l'API renvoie une liste vide ou une erreur ;
- la pellicule disparaît sous quatre photos.

Supprimer `chiffres-vitrine.spec.ts`. Vérifier que `recherche-site.spec.ts`, `recherche-diplomes.spec.ts` et `page-bientot.spec.ts` passent encore avec le nouvel en-tête.

## 9. Ordre de réalisation

Chaque lot compile, passe les tests et fait l'objet d'un commit.

1. **Socle** : police, jetons, partiel `_vitrine.scss`, dossier d'images, constantes de `contenu-vitrine.ts`.
2. **En-tête et pied** : refonte, puis contrôle des trois autres pages publiques qui les utilisent.
3. **Bannière et bandeau** : titre, recherche, arches, pastilles, entrée animée.
4. **Campus et volets** de la plateforme.
5. **Profils et promotions** (pellicule, flèches, chiffres).
6. **Actualités, témoignages, appel final** ; suppression de `chiffres-vitrine` et de la section des étapes.
7. **Finitions** : tests, AXE, responsive, budgets de style, nettoyage du code mort (`ETAPES_ADHESION`, anciennes interfaces, image `homepage2.jpg`, lue seulement par l'ancienne bannière).

## 10. Vérification avant la demande de fusion

Depuis `frontend/` :

```bash
npx ng test --watch=false
```

```bash
npx ng build
```

Puis, pile Docker lancée, dans le navigateur sur `http://localhost:4200` :

- la page à 375, 768 et 1440 px de large, sans défilement horizontal ;
- la recherche de la bannière, les volets, les flèches de la pellicule, le menu mobile, les ancres ;
- la page sans événement ni témoignage en base, puis avec les données de démonstration ;
- les animations coupées quand le système demande moins de mouvement ;
- AXE sans erreur sur `/`, `/recherche`, `/annuaire-diplomes` et une page « pas encore disponible ».

Demande de fusion vers `develop` une fois ces points validés.

## 11. Risques

- **Photos trop petites** : rendu flou sur la vue du campus et les volets tant que les originaux ne sont pas fournis.
- **Budgets de style** : la bannière et les volets sont les feuilles les plus lourdes ; les découper si elles approchent 6 kB.
- **En-tête partagé** : toute régression touche quatre pages publiques ; le lot 2 se termine par leur contrôle.
- **Poids de la page** : une vingtaine de photos ; chargement différé partout sauf dans la bannière.
