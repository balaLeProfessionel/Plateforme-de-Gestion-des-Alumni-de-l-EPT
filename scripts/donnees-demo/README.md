# Données de démonstration

Remplissent la base de **développement** avec des données réalistes : 32 membres (alumni, étudiants,
personnel, visiteurs) avec formations et expériences, 6 organismes, 15 événements (dont 6 avec
illustration 16:9 et 13 à venir) et leurs participations, 14 offres de mentorat et des mentorats
dans tous les états, avec séances et évaluations.

```bash
scripts/donnees-demo/charger.sh adresse.du.compte@modele
```

- La pile Docker doit tourner (`docker compose up`).
- Les comptes de démonstration (`…@demo.ept-alumni.invalid`) reprennent le mot de passe du compte
  modèle passé en argument ; sans argument, on ne peut pas s'y connecter.
- `admin@demo.ept-alumni.invalid` (Mame Diarra Ndour) est le compte d'administration : seul rôle qui
  crée et gère les programmes de mentorat et consulte leur tableau de bord.
- Deux programmes de mentorat, datés par rapport au jour du chargement : « Orientation des lycéens »
  (en cours ; Awa Thiam mentore volontaire, un mentorat accepté avec une étape franchie et une demande
  en attente) et « Préparation aux concours » (date de fin passée, encore ouvert : l'administration
  voit l'avertissement « pensez à clore »).
- Rejouable sans doublon : les identifiants sont stables. Les dates des événements sont calculées
  par rapport au jour du premier chargement.
- Données étendues (`donnees-demo-etendues.sql`, chargées après la base) : environ 120 membres de plus
  (alumni de 2002 à 2025 avec stages, postes successifs, masters et certifications ; étudiants ;
  personnel ; visiteurs), 16 organismes avec logo, 30 événements dont une vingtaine illustrés, une
  trentaine d'offres de mentorat, une soixantaine de mentorats dans tous les états (séances,
  évaluations) et deux programmes de plus. Trois membres sur quatre ont un portrait.
- Les portraits sont **dessinés** par `generer-visuels.py` (teint, coiffure, foulard, lunettes, tenue
  tirés au hasard) : aucune photo de personne réelle. Logos et visuels d'événements sont aussi générés.
- Témoignages (`donnees-demo-temoignages.sql`) : 3 témoignages **fictifs** de membres de démonstration pour la
  page d'accueil, à ne jamais charger en production. La table `temoignages` doit exister : le backend à jour
  doit avoir démarré au moins une fois.
- Pour modifier les données étendues : éditer `generer-sql-etendu.py` puis
  `python generer-sql-etendu.py donnees-demo-etendues.sql visuels-etendus.json`.
- Insertion (`donnees-demo-insertion.sql`, chargé après les données étendues) : situations **fictives** des alumni de
  démonstration pour les statistiques (en poste, entrepreneur, en recherche, en études, autre, ou non déclarée),
  avec leur historique (source `DEMO`). Ceux qui ne sont plus en poste voient leur poste en cours clos ; une partie
  devient master ou doctorat ; le pays de résidence suit l'organisme du poste ; le genre (fictif) est celui que le
  générateur donne au membre (liste de prénoms `PRENOMS_F` / `PRENOMS_H`). À ne jamais charger en production.
- Fil d'actualité (`donnees-demo-publications.sql`, chargé en dernier) : 35 publications des membres de
  démonstration sur les dix derniers jours (offres de stage et d'emploi, retours d'expérience, questions
  d'étudiants, annonces officielles et appels à projets de l'administration, publications réservées aux
  alumni ou aux étudiants), avec une centaine de commentaires dont des réponses de l'auteur et quelques
  centaines de « J'aime ». Pour les modifier : éditer `generer-sql-publications.py` puis
  `python generer-sql-publications.py donnees-demo-publications.sql`.
- Pour modifier les données, éditer `generer-sql.py` puis régénérer :
  `python generer-sql.py donnees-demo.sql`.
- Articles (`donnees-demo-articles.sql`, chargé après le fil) : 8 articles de fond publiés par des membres de
  démonstration (parcours, carrière, entrepreneuriat, recherche, vie de l'école), avec leur publication
  porteuse dans le fil et des « J'aime ». Pour les modifier : éditer `generer-sql-articles.py` puis
  `python generer-sql-articles.py donnees-demo-articles.sql`.
- Messagerie (`donnees-demo-messagerie.sql`) : 20 communautés créées par des membres (7 de ville, 5 de secteur,
  8 d'intérêt dont 2 « sur demande »), dont les membres sont choisis d'après leur profil (ville, filière) ; des
  discussions dans ces communautés et dans les communautés de promo ; 10 groupes privés (bureau de promo, chantier,
  révisions, start-up, gala…) ; une centaine de conversations directes (conseils d'alumni, stages, CV,
  recommandations, retrouvailles). Environ 1 000 messages étalés sur cinq semaines, jusqu'à quelques minutes avant
  le chargement. Le compte modèle passé à `charger.sh` rejoint six communautés et deux groupes, et huit membres lui
  écrivent : il voit des messages non lus. Aucune nouvelle table. Pour les modifier : éditer
  `generer-sql-messagerie.py` puis `python generer-sql-messagerie.py donnees-demo-messagerie.sql`.
- Photos (`photos-libres.json`) : 59 photos **libres de droits** (CC0 ou domaine public, Wikimedia Commons),
  sans personne reconnaissable. Elles illustrent la plupart des publications du fil, cinq articles sur huit et
  la plupart des événements (à la place des visuels dessinés). Une partie reste volontairement sans image
  pour montrer cet affichage. `telecharger-photos.py` les télécharge (cache local `.cache-photos/`, ignoré
  par Git), les recadre en 16:9 comme l'application et écrit le SQL qui les rattache. Chaque entrée garde
  l'adresse de la page source, l'auteur et la licence : pour changer une photo, remplacer son entrée.
- Module stages (`donnees-demo-stages.sql`, chargé en dernier, avec des PDF de démonstration pour les CV, les
  conventions signées et les rapports) :
  - `admin@demo.ept-alumni.invalid` devient super administrateur (responsabilité Stages comprise) ;
  - tous les étudiants de démonstration reçoivent une classe ; Aminata Thiam est doctorante (stage de recherche) ;
  - Ousmane Badji est chef du département Génie Électromécanique ; Abdoulaye Sow et Pierre Mendy encadrent des stages ;
  - offres : PFE et maîtrise de Saloum Analytics, alternance de Teranga Télécom, stage ouvrier de Cap-Vert Construction
    (candidatures closes, liste définitive en préparation), maîtrise de Baobab Énergie (liste publiée), PFE de Sahel
    AgriTech à vérifier ;
  - stages à chaque étape : convention, évaluation et rapport complets (Coumba Diagne, Yacine Diouf l'an dernier),
    évaluation en brouillon et rapport attendu (Alassane Diallo), PFE en cours avec convention à compléter (Elhadji
    Kane), déclaration en attente (Khoudia Seck) ; une sollicitation dans l'historique.
- Module enquêtes (`donnees-demo-enquetes.sql`, chargé en dernier) :
  - 5 questionnaires dans la bibliothèque : insertion des diplômés (12 questions, les 7 types), satisfaction des élèves,
    bilan de stage, besoins en formation continue, et retour sur la Journée des anciens (le seul encore modifiable) ;
  - 6 campagnes, une par statut, datées par rapport au jour du chargement :
    - ouvertes : « Enquête d'insertion 2026 » (alumni des promotions 2018 à 2024, nominative, relance manuelle faite)
      et « Satisfaction des élèves » (tous les étudiants, anonyme, clôture dans trois jours, rappel J-7 parti) ;
    - programmée : « Besoins en formation continue » (ouverture dans quatre jours) ;
    - brouillon : « Retour sur la Journée des anciens » ;
    - clôturée : « Bilan des stages d'été » (DIC2 et DIC3) ;
    - archivée : « Enquête d'insertion 2025 » ;
  - les invitations suivent les règles du serveur (comptes actifs à l'adresse vérifiée) ; seuls les comptes de
    démonstration répondent (envoyées ou en cours de saisie), avec des réponses cohérentes (secteur selon la filière,
    salaire selon le pays et l'ancienneté). Les autres comptes invités, dont le compte modèle s'il est concerné, voient
    l'enquête dans le bandeau de l'accueil et dans la cloche ;
  - pour les modifier : éditer `generer-sql-enquetes.py` puis `python generer-sql-enquetes.py donnees-demo-enquetes.sql`.
- Pile de démonstration isolée : `demo/demo.ps1` (voir [`demo/README.md`](../../demo/README.md)) recharge tout
  dans une pile Docker à part, avec un mot de passe connu pour tous les comptes. `charger.sh` charge toujours aussi
  dans la pile de développement, comme avant.
- Compte principal (`donnees-demo-compte-principal.sql`) : Ibrahima Faye, alumni GIT 2016, profil complet. Il sert de
  compte modèle dans la pile de démonstration (messages non lus, communautés, candidatures…).
- Offres d'emploi (`donnees-demo-emploi-organismes.sql` puis `generer-sql-emploi.mjs`, exécuté à chaque chargement) :
  ~60 offres gérées et relayées dans tous les états, candidatures avec historique et CV, questions, signalements ; six
  organismes en attente de validation pour la file de vérification. Pour les modifier : éditer `generer-sql-emploi.mjs`.
- Mobilités (`donnees-demo-mobilites.sql`) : offres de trois établissements partenaires (publiée, close, liste
  publiée, retirée), candidatures à chaque statut avec leurs pièces, mobilités sortantes et entrantes (proposée,
  prévue, en cours, terminée, refusée, annulée), historique.
- Partenariats (`donnees-demo-partenariats.sql`) : conventions-cadres dans tous les statuts (dont une qui expire dans
  45 jours et une en préavis de résiliation), accords de stage et de mobilité, pièces et historique.
- Profils (`donnees-demo-profils.sql`) : compétences tirées de la filière et langues pour tous les membres.
- Modération (`donnees-demo-moderation.sql`) : publications signalées (en attente, masquée, rejetée), blocages,
  journal des décisions de l'administration.
- Compléments (`donnees-demo-complements.sql`) : fiches de poste jointes aux offres de stage, historique des imports
  de CV par l'IA (validés, abandonnés, en échec, sans brouillon conservé), ciblage par filière de la campagne
  d'enquête programmée.
- Statuts (`donnees-demo-statuts.sql`) : complète les modules pour que **chaque statut possible** apparaisse avec un
  parcours plausible. Stages : offres publiées, soumise, refusées (avec motif), retirée, listes publiées ; candidatures
  en attente, retenues, non retenues, retirées ; stages en préparation, confirmés, annulé, déclarés, refusés ;
  conventions, évaluations et rapports à chaque étape (dont un rapport en retard) ; un chef de département par
  filière. Mentorat : programmes en brouillon, ouverts, en cours (binômes et étapes atteintes) et clos ; séances
  annulées. Divers : événements annulés, article en brouillon et supprimé, comptes suspendus, accord résilié,
  convention annulée, mobilité annulée. Les statuts possibles sont ceux des enums `Statut*` du backend : quand un
  statut est ajouté au code, ajouter ici une ligne qui l'illustre.
- Communautés de promo (`donnees-demo-communautes.sql`, avant la messagerie) : l'application crée les communautés
  automatiques au démarrage ; dans la pile de démonstration, les membres arrivent après. Ce fichier crée les
  communautés de promo (même clé que l'application) pour y écrire les discussions ; `demo.ps1` redémarre ensuite
  l'API, qui y range tous les membres et crée les communautés de filière.
- Fonctions (`donnees-demo-fonctions.sql`) : ce qu'aucun module ne montrait. Fiches complètes des organismes
  (secteur, statut juridique, effectif, téléphone, adresse) et un organisme suspendu ; deux administrateurs aux
  responsabilités limitées (stages et partenariats ; communication) ; journal avec toutes les actions ; motifs
  d'annulation des mentorats ; aperçus de liens dans le fil ; déclarations de situation reportées ; licences et
  mastères ; séminaires ; offre de stage de recherche ; images des offres de stage ; résiliation à l'initiative de
  l'école ; historiques complets ; pièces jointes (PDF et photos) dans la messagerie ; **notifications de chaque
  type** (compte, emploi, événement, mentorat, message, mobilité, partenariat), tirées des données.
- Photos de profil (`visages/`, `visages.json`, `donnees-demo-visages.sql`) : visages photoréalistes de personnes
  **qui n'existent pas**, générés par IA. Ils viennent du jeu de données SFHQ-T2I (David Beniaguev, licence MIT,
  https://github.com/SelfishGene/SFHQ-T2I-dataset), échantillon publié sur Hugging Face
  (`bitmind/SyntheticFacesHighQuality-T2I`). Ils ont été triés à la main : adultes, cadrage de portrait, sexe et
  tranche d'âge accordés à chaque membre. `poser-visages.py` les copie au chargement à la place des portraits
  dessinés. Pour changer l'attribution, modifier `visages-selection.txt` ou les comptes fixés en tête de
  `preparer-visages.py`, puis relancer ce dernier : il faut l'échantillon téléchargé et un export des membres (commande
  en tête du script).
- Pièces jointes : `generer-pdf-pieces.mjs` (Node) crée un PDF pour chaque pièce déclarée en base par les modules
  ci-dessus.
