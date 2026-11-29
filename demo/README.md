# Pile de démonstration

Une commande donne, sur n'importe quel poste, **la même plateforme remplie des mêmes données réalistes**, prête pour
une vidéo ou une soutenance. Elle est **isolée de la pile de développement** : autres conteneurs, autres volumes,
autre port. Vos données de développement ne sont jamais touchées. Le code de l'application n'est pas modifié.

## Lancer

Seul Docker Desktop est nécessaire : Python, Node et psql tournent dans un conteneur.

```powershell
.\demo\demo.ps1
```

Sous Git Bash, Linux ou macOS : `demo/demo.sh`.

La commande repart **toujours de zéro**. Elle supprime la pile de démo, reconstruit les images à partir du code actuel,
démarre la base, l'API et le site, puis charge toutes les données. Comptez une dizaine de minutes la première fois
(construction des images), puis deux ou trois minutes.

Le site est ensuite sur **http://localhost:4300**.

| Commande | Effet |
|---|---|
| `demo.ps1` | Repart de zéro (recommandé avant chaque tournage). |
| `demo.ps1 demarrer` | Relance la démo en gardant ses données, par exemple après un redémarrage du PC. |
| `demo.ps1 arreter` | Arrête la démo. Ses données sont gardées. |
| `demo.ps1 supprimer` | Supprime la démo et ses données. |
| `demo.ps1 bilan` | Affiche le volume par table et les tables encore vides. |
| `demo.ps1 journaux` | Affiche les journaux de l'API de démo. |

> **Mémoire.** Docker est limité à 4 Go sur nos postes (`.wslconfig`). La démo et la pile de développement ne
> tiennent pas ensemble : `demo.ps1` arrête d'abord la pile de développement, sans toucher à ses données. Pour la
> retrouver : `docker compose up --watch` à la racine du projet.

## Comptes

Tous les comptes de la démo ont le même mot de passe, `DEMO_MOT_DE_PASSE` dans
[`demo.env`](demo.env).

| Rôle | Compte | Ce qu'il montre |
|---|---|---|
| Alumni, **compte principal** | `ibrahima.faye93@gmail.com` | GIT 2016, ingénieur chez Jàmm Pay. Profil complet, messages non lus, communautés, candidatures à des offres d'emploi, enquête à remplir, un membre bloqué. |
| Administration EPT (super administrateur) | `mamediarra.ndour@ept.sn` | Tableau de bord, comptes, modération (signalements en attente), offres à vérifier, stages, mobilités, partenariats, enquêtes, mentorat, journal. |
| Étudiante DIC3 | `aida.sene@ept.edu.sn` | Retenue pour le double diplôme à Paris (mobilité prévue), candidatures, stages, mentorat. |
| Personnel, chef de département | `obadji@ept.sn` | Génie Électromécanique : encadrement des stages, candidature à un séjour d'enseignement. |
| Organisme recruteur | `recrutement@dakarcloud.sn` | Offres d'emploi dans tous les états, candidatures à trier. |
| Établissement partenaire | `relations.internationales@iesp-paris.fr` | Offres de mobilité, double diplôme, accueil d'un étudiant entrant. |
| Organisme en attente de validation | `garagembayeetfils@gmail.com` | Ce que voit un organisme pas encore validé. |
| Visiteur | `claire.dubois@orange.fr` | Accès réservé (#214). |

Les autres membres (environ 190 : alumni, élèves, personnel, organismes, visiteurs) ont aussi des comptes, avec le
même mot de passe.

**Adresses e-mail.** Elles ressemblent à celles de vrais utilisateurs :

- élèves : `prenom.nom@ept.edu.sn` ;
- personnel : `@ept.sn` ou `@ept.edu.sn` ;
- alumni et visiteurs : Gmail, Yahoo, Hotmail, Outlook ou Orange, sous des formes variées (`moussadiop93@gmail.com`,
  `a.sarr@…`) ;
- entreprises : leur domaine ; petites structures : une adresse Gmail.

Elles sont posées en **dernière étape** du chargement de démo
([`donnees-demo-adresses-realistes.sql`](../scripts/donnees-demo/donnees-demo-adresses-realistes.sql)) : les scripts
de données, eux, retrouvent les membres par leur adresse interne `…@demo.ept-alumni.invalid`. Ces adresses ne
reçoivent rien, car l'application n'envoie aucun e-mail : `EmailService` écrit seulement dans les journaux. **Si un
envoi SMTP est branché un jour, il faudra le désactiver dans `demo.env`.**

## Ce qui est chargé

Les données sont dans [`scripts/donnees-demo/`](../scripts/donnees-demo/README.md). Il y a un fichier par module,
chargé dans cet ordre par `charger.sh` :

| Module | Fichier(s) |
|---|---|
| Membres, organismes, parcours, événements, mentorat | `donnees-demo.sql`, `donnees-demo-etendues.sql` |
| Compte principal de la vidéo | `donnees-demo-compte-principal.sql` |
| Témoignages, fil d'actualité, articles | `donnees-demo-temoignages.sql`, `-publications.sql`, `-articles.sql` |
| Messagerie | `donnees-demo-messagerie.sql` |
| Stages | `donnees-demo-stages.sql` |
| Enquêtes | `donnees-demo-enquetes.sql` |
| Offres d'emploi | `donnees-demo-emploi-organismes.sql` puis `generer-sql-emploi.mjs` |
| Mobilités | `donnees-demo-mobilites.sql` |
| Partenariats | `donnees-demo-partenariats.sql` |
| Compétences et langues | `donnees-demo-profils.sql` |
| Modération, blocages, journal admin | `donnees-demo-moderation.sql` |
| Fiches de poste des stages, imports de CV, ciblage d'enquête par filière | `donnees-demo-complements.sql` |
| Tous les statuts possibles (stages, mentorat, événements, comptes, partenariats, mobilités) | `donnees-demo-statuts.sql` |
| Fiches d'organisme, équipe d'administration, journal, liens dans le fil, pièces jointes de la messagerie, images des offres de stage, notifications de chaque type | `donnees-demo-fonctions.sql` |
| Communautés de promo (avant la messagerie) | `donnees-demo-communautes.sql` |
| Photos de profil | `donnees-demo-visages.sql` (et `visages/`) |

**Photos de profil** : des visages photoréalistes de personnes qui n'existent pas (images générées par IA, jeu de
données SFHQ-T2I sous licence MIT), choisis selon le sexe et l'âge de chaque membre. Aucune vraie personne n'apparaît,
la vidéo peut donc être diffusée. Ils sont dans le dépôt (`scripts/donnees-demo/visages/`) : rien à télécharger.

Logos, visuels et PDF (CV, conventions, rapports, pièces jointes) sont générés ou téléchargés pendant le
chargement. Les photos libres de droits sont gardées en cache dans `scripts/donnees-demo/.cache-photos/`.

**Les dates sont relatives au jour du chargement** : une offre « publiée il y a 3 jours » l'est toujours, quel que
soit le jour du tournage. Rechargez la démo la veille ou le jour même.

## Mettre à jour les données

1. Modifier le fichier du module concerné. Les offres d'emploi sont générées au chargement par
   `generer-sql-emploi.mjs` : c'est ce script qu'on modifie.
2. Relancer `.\demo\demo.ps1` et vérifier sur http://localhost:4300. Toujours la commande complète : relancer seul le
   conteneur `chargeur` sur une base déjà chargée échoue, car les adresses internes ont déjà été remplacées.
3. Committer : l'autre poste obtient exactement les mêmes données au prochain `demo.ps1`.

Pour ajouter un module :

- créer `scripts/donnees-demo/donnees-demo-<module>.sql` ;
- lui donner des identifiants stables, avec un préfixe propre au module (par exemple `d3500000-…`) ;
- ajouter une ligne `charger …` dans `charger.sh`.

`demo.ps1 bilan` liste les tables encore vides : c'est souvent le signe d'un nouveau module de l'application sans
données de démo. Une table remplie peut aussi cacher une fonction sans données : une colonne toujours vide (pièce
jointe, lien, motif…) ou une valeur d'enum du backend jamais utilisée. Quand le code évolue, comparer les enums
`Statut*`, `Type*`, `Action*` du backend aux valeurs présentes en base.

Après le chargement, `demo.ps1` **redémarre l'API** : c'est à son démarrage qu'elle range chaque membre dans ses
communautés automatiques (promo, filière, promo × filière), et les membres n'existaient pas encore au premier.

## Fichiers de ce dossier

| Fichier | Rôle |
|---|---|
| `demo.ps1`, `demo.sh` | Point d'entrée. |
| `demo.env` | Port, mot de passe des comptes, compte principal (valeurs de test). |
| `docker-compose.demo.yml` | Se superpose à `docker-compose.prod.yml` : noms, volumes et port propres à la démo, service `chargeur`. |
| `images/api.Dockerfile` | JAR de l'API, construit en réutilisant les dépendances Maven déjà en cache. |
| `visuels/` | Conteneur Python + Pillow : portraits, logos, visuels d'événements, photos libres recadrées. |
| `chargeur/` | Conteneur psql + Node (à partir d'images déjà présentes, rien à télécharger) : attend l'API, charge les données, fixe les mots de passe, pose les adresses réalistes et affiche le bilan. |
