# Flore Partage

> [English version](README_EN.md) · Auteur : **RABENARIVO Erica**

Application Android **(Java / XML)** de découverte et de partage de photos de plantes, accompagnée d'une API **Spring Boot** et d'une base **PostgreSQL**. Autour d'une photo, on retrouve un lieu (approximatif ou précis), une période d'observation, des indications d'accès, une description, une espèce botanique et un commentaire audio facultatif.

L'application fonctionne en **mode anonyme** (consultation, j'aime, signalement, commentaires, inscription) ou **mode connecté** (publication publique ou réservée à un groupe, brouillons synchronisés, suivi de membres, notifications).

## Sommaire

- [Fonctionnalités](#fonctionnalités)
- [Aperçu de l'application](#aperçu-de-lapplication)
- [Aperçu de l'architecture](#aperçu-de-larchitecture)
- [Diagrammes UML](#diagrammes-uml)
- [Installation et lancement](#installation-et-lancement)
- [Comptes de démonstration](#comptes-de-démonstration)
- [Tests et vérifications](#tests-et-vérifications)
- [API REST](#api-rest)
- [Base de données](#base-de-données)
- [Choix techniques](#choix-techniques)
- [Sécurité, limites et pistes](#sécurité-limites-et-pistes)
- [Licence](#licence)

## Fonctionnalités

### Parcours et recherche

- **Fil public** : liste ou grille, chargement paginé et ordre mélangé (graine) pour un flux aléatoire.
- **Carte** : points des publications sur OpenStreetMap (osmdroid), avec accès à la fiche détaillée.
- **Filtres** : lieu, période ou date, auteur, rayon autour d'un point, espèce ou genre botanique.
- **Fiche détaillée** : photo, informations, espèce, commentaires (connectés ou anonymes), likes, signalements, audio, suivi de l'auteur et itinéraire.
- **Photos similaires** : même espèce, même genre, puis rapprochement visuel léger (voir [Choix techniques](#choix-techniques)).
- **Itinéraire** : calcul serveur via OSRM puis ouverture dans une application de cartographie (Intent Android).

### Publier et partager

- **Deux façons de choisir une photo** : depuis la galerie (`ACTION_OPEN_DOCUMENT`) ou en prenant une photo avec l'application appareil photo (`ACTION_IMAGE_CAPTURE` + `FileProvider`). L'aperçu est chargé hors du thread principal.
- **Informations** : nom de la plante, lieu, date ou période, latitude/longitude (ou position du téléphone), lieu approximatif, description, indications d'accès.
- **Enrichissement** : identification Pl@ntNet, recherche et association d'une espèce via GBIF, commentaire audio M4A.
- **Brouillons** : enregistrement local SQLite puis synchronisation serveur pour un compte connecté ; publication explicite ensuite.
- **Groupes** : création, adhésion et publication réservée aux membres.

### Groupes : créer, rejoindre, entrer

1. Se connecter, puis ouvrir l'onglet **Groupes** dans la barre de navigation.
2. **Créer** : saisir un nom puis appuyer sur **Créer le groupe**. Le groupe est créé, le créateur en est propriétaire et membre, et le fil du groupe s'ouvre directement.
3. **Rejoindre** : appuyer sur un groupe de la liste, confirmer **Rejoindre ce groupe**. L'adhésion est enregistrée puis le fil du groupe s'ouvre.
4. **Entrer** : appuyer ensuite sur un groupe rejoint pour ouvrir son fil ; seuls ses membres peuvent lire ses publications.
5. **Publier dans un groupe** : dans **Nouvelle observation**, appuyer sur le bouton de destination (par défaut « Public ») et choisir le groupe. La visibilité devient `group` et seuls les membres y ont accès.

### Interactions et réseau

- **Anonyme** : consulter les publications publiques, aimer/retirer un j'aime, signaler un contenu, commenter (identifié par l'appareil).
- **Connecté** : profil, annuaire des membres, suivi / désabonnement, compteurs d'abonnés et d'abonnements.
- **Notifications** : les publications d'un membre suivi, les publications correspondant à un lieu ou une plante suivis, et les publications d'un groupe dont on est membre sont listées dans l'application ; les notifications push FCM sont facultatives. Les brouillons ne sont jamais annoncés.

## Aperçu de l'application

| Accueil | Fil public — liste |
| :---: | :---: |
| ![Accueil](docs/screenshots/01-accueil.png) | ![Fil public en liste](docs/screenshots/02-fil-public.png) |
| **Fil public — grille** | **Carte des observations** |
| ![Fil public en grille](docs/screenshots/03-fil-public-grille.png) | ![Carte OpenStreetMap](docs/screenshots/04-carte.png) |
| **Filtres de recherche** | **Détail d'une observation** |
| ![Filtres de recherche](docs/screenshots/05-filtres.png) | ![Détail d'une observation](docs/screenshots/06-detail-observation.png) |
| **Commentaires et actions** | **Photos similaires** |
| ![Commentaires et actions](docs/screenshots/07-commentaires.png) | ![Photos similaires](docs/screenshots/08-photos-similaires.png) |
| **Itinéraire — choix** | **Itinéraire calculé (OSRM)** |
| ![Choix de l'itinéraire](docs/screenshots/09-itineraire.png) | ![Itinéraire sur la carte](docs/screenshots/10-itineraire-carte.png) |
| **Groupes** | **Fil d'un groupe** |
| ![Groupes](docs/screenshots/11-groupes.png) | ![Fil d'un groupe](docs/screenshots/12-fil-groupe.png) |
| **Notifications** | **Nouvelle observation** |
| ![Notifications](docs/screenshots/13-notifications.png) | ![Nouvelle observation](docs/screenshots/14-nouvelle-observation.png) |
| **Photo choisie depuis la galerie** | **Photo prise avec l'appareil photo** |
| ![Photo choisie dans la galerie](docs/screenshots/15-photo-galerie.png) | ![Photo prise avec l'appareil photo](docs/screenshots/16-photo-appareil.png) |

Captures réelles prises sur l'émulateur Pixel 9 (Android 17, API 37) avec l'application connectée au serveur local et le jeu de démonstration : 6 comptes, 2 groupes, 10 publications illustrées par des photos libres de Wikimedia Commons (voir les [crédits](serveur/src/test/resources/photos/CREDITS.md)). Les captures sont redimensionnées à 540 px de large pour la documentation.

## Aperçu de l'architecture

| Couche | Technologies |
|---|---|
| Application Android | Java 11, XML, AppCompat, ViewModel/LiveData, SQLite, osmdroid, ExifInterface, Firebase Messaging (facultatif) |
| API serveur | Java 21, Spring Boot 4.2 (Web MVC, Data JPA), Spring Security Crypto (BCrypt) |
| Base de données | PostgreSQL (13 tables, initialisation par `schema.sql`) |
| Stockage des médias | Photos JPEG et audios M4A sur disque serveur (volume éphémère sur Render) |
| Services externes | Pl@ntNet (identification), GBIF (référentiel botanique), OSRM / OpenStreetMap (itinéraire et carte), Firebase Cloud Messaging (push) |

L'APK ne contient aucun secret : la clé Pl@ntNet, les accès PostgreSQL et le compte de service Firebase restent côté serveur. Les tests et la configuration sont décrits dans [DOCUMENTATION_TECHNIQUE.md](DOCUMENTATION_TECHNIQUE.md).

## Diagrammes UML

Les diagrammes sont disponibles dans `docs/uml/` en PNG, PDF et sources PlantUML :

- **Composants** — [PNG](docs/uml/01_composants.png) · [PDF](docs/uml/01_composants.pdf) · [PlantUML](docs/uml/01_composants.puml)

  ![Diagramme de composants](docs/uml/01_composants.png)

- **Classes de l'application** — [PNG](docs/uml/02_classes_application.png) · [PDF](docs/uml/02_classes_application.pdf) · [PlantUML](docs/uml/02_classes_application.puml)

  ![Diagramme de classes](docs/uml/02_classes_application.png)

- **Séquence de publication** — [PNG](docs/uml/03_sequence_publication.png) · [PDF](docs/uml/03_sequence_publication.pdf) · [PlantUML](docs/uml/03_sequence_publication.puml)

  ![Séquence de publication](docs/uml/03_sequence_publication.png)

La Javadoc HTML n'est pas versionnée (artefact généré) : elle se reconstruit avec `./gradlew javadoc` à la racine (sortie `app/build/docs/javadoc/`) et `./gradlew javadoc` dans `serveur/` (sortie `serveur/build/docs/javadoc/`).

## Installation et lancement

### 1. Application Android

Prérequis : Android Studio récent (AGP 9.4, `compileSdk 37`) ou SDK Android en ligne de commande, JDK fourni par Android Studio (`JAVA_HOME`).

```bash
# Compiler l'APK de debug
./gradlew :app:assembleDebug
# APK généré : app/build/outputs/apk/debug/app-debug.apk

# Compiler l'APK de release (signé avec la clé de debug pour la démonstration)
./gradlew :app:assembleRelease
# APK généré : app/build/outputs/apk/release/app-release.apk
```

Sous Windows, remplacer `./gradlew` par `.\gradlew.bat`.

L'APK de démonstration est aussi disponible à la racine : **`FlorePartage.apk`**.

- **Option A — téléphone** : installer `FlorePartage.apk` (autoriser les sources inconnues).
- **Option B — Android Studio** : ouvrir le dossier du projet, laisser Gradle synchroniser, choisir un émulateur ou un appareil, puis exécuter la configuration `app`.
- L'adresse du serveur est configurable dans l'application via **Compte → Serveur** (ou l'écran **Paramètres serveur**). Tester la connexion puis enregistrer.
- Le serveur de démonstration déjà déployé est `https://flore-partage-serveur.onrender.com` (`GET /api/etat`). La première requête peut prendre environ une minute : l'offre gratuite Render endort le service après 15 minutes d'inactivité.

### 2. Serveur Spring Boot

Prérequis : JDK 21 et PostgreSQL. Le dossier `serveur/` est un projet Gradle autonome.

Créer un rôle et les bases (une base d'exécution et une base de test) :

```sql
CREATE ROLE florepartage LOGIN PASSWORD 'florepartage';
CREATE DATABASE florepartage OWNER florepartage;
CREATE DATABASE florepartage_test OWNER florepartage;
```

Configuration par défaut (`serveur/src/main/resources/application.properties`) : `jdbc:postgresql://localhost:5432/florepartage`, utilisateur et mot de passe `florepartage`. Les variables d'environnement suivantes permettent de tout surcharger :

| Variable | Rôle |
|---|---|
| `SPRING_DATASOURCE_URL` | URL JDBC PostgreSQL |
| `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` | Identifiants de la base |
| `PLANTNET_API_KEY` | Clé Pl@ntNet (sinon la route d'identification renvoie une erreur explicite) |
| `FIREBASE_CREDENTIALS` | Chemin du JSON de compte de service Firebase (sinon push désactivé) |
| `SERVER_ADDRESS` / `PORT` | Écoute du serveur (`127.0.0.1:8080` par défaut ; `0.0.0.0` sur hébergeur) |
| `DB_POOL` | Taille du pool Hikari (5 par défaut) |

Le schéma est appliqué automatiquement au démarrage (`spring.sql.init.mode=always`, `schema.sql` idempotent). Lancer le serveur :

```bash
cd serveur
./gradlew bootJar
java -jar build/libs/flore-partage-serveur.jar
# ou, sous Windows, avec détection automatique de JAVA_HOME et de la clé Pl@ntNet locale :
./lancer-serveur.ps1
```

Vérifier : `curl http://127.0.0.1:8080/api/etat` doit renvoyer un JSON contenant `"service":"flore-partage"`.

Pour créer le jeu de démonstration (6 comptes, 8 abonnements, 2 groupes et 10 publications avec 9 espèces GBIF, likes et commentaires) une fois le serveur démarré :

```powershell
cd serveur
./seed-demo.ps1
```

Le script est idempotent : relancé, il met à jour les publications existantes sans créer de doublon. Par défaut il vise `http://127.0.0.1:8080` ; l'option `-Serveur` permet de cibler une autre instance. Les photos de démonstration sont versionnées dans `serveur/src/test/resources/photos/` avec leurs crédits et licences (Wikimedia Commons, hors licence MIT du code).

Les photos et audios sont écrits dans `serveur/donnees/` (ignoré par Git). Le dossier `serveur/plantnet.local.properties` peut contenir `plantnet.api-key=VOTRE_CLE` ; il n'est pas versionné.

### 3. Déploiement

Le fichier `render.yaml` décrit un service web Docker gratuit (`serveur/Dockerfile`) à la racine `serveur/`. Renseigner dans Render les variables `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `PLANTNET_API_KEY` et éventuellement `FIREBASE_CREDENTIALS`. Le disque Render gratuit étant éphémère, les photos et audios envoyés disparaissent au redéploiement ; les données PostgreSQL restent dans Neon.

## Comptes de démonstration

Comptes créés par `serveur/seed-demo.ps1` :

| Pseudo | Courriel | Mot de passe |
|---|---|---|
| Camille, Lucas, Ines, Noah, Jade, Hugo | `camille@flore.test`, `lucas@flore.test`, etc. | `FlorePartage2026!` |

Le jeu de démonstration comprend aussi 2 groupes (« Botanistes du Peyrou » et « Herbiers méditerranéens »), 8 abonnements, 10 observations, 30 likes et 13 commentaires.

## Tests et vérifications

### Serveur (63 tests JUnit / Spring Boot)

Les tests d'intégration utilisent la base `florepartage_test` et vident les tables avant chaque test (`SupportTest`).

```bash
cd serveur
# Linux / macOS
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/florepartage_test ./gradlew test
# Windows PowerShell
$env:SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:5432/florepartage_test"
.\gradlew.bat test
```

Les tests couvrent notamment : comptes et sessions, critères de recherche, observations (validation, idempotence, brouillons, filtres), groupes, interactions (likes, commentaires, signalements), suivis et notifications (publiques, lieu/plante, groupes), espèces et clients externes (Pl@ntNet, GBIF, OSRM simulés), et la similarité (métadonnées + empreinte visuelle).

### Application Android

```bash
./gradlew :app:compileDebugJavaWithJavac
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
./gradlew :app:lintDebug
```

Dernière vérification : compilation Java debug et release, `assembleDebug`, `assembleRelease`, `lintDebug` (succès, avertissements non bloquants), 63 tests serveur au vert et parcours réels sur émulateur API 37, dont la galerie et l'appareil photo.

## API REST

Principales routes (les réponses et erreurs sont en JSON ; l'authentification utilise `Authorization: Bearer <jeton>` pour les routes connectées) :

| Domaine | Routes |
|---|---|
| Santé | `GET /api/etat` |
| Comptes | `POST /api/comptes`, `POST /api/session`, `GET /api/compte`, `DELETE /api/session` |
| Profils et suivi | `GET /api/comptes`, `GET /api/comptes/{id}`, `POST`/`DELETE /api/comptes/{id}/suivre`, `GET /api/comptes/{id}/abonnes`, `GET /api/comptes/{id}/abonnements` |
| Observations | `PUT /api/observations/{id}` (multipart), `GET /api/mes-observations`, `POST /api/observations/{id}/publier`, `GET /api/observations` (filtres), `GET`/`DELETE /api/observations/{id}`, `GET /api/observations/{id}/similaires`, `GET /api/observations/{id}/photo`, `/miniature`, `/audio`, `GET /api/carte`, `GET /api/nouveautes` |
| Interactions | `GET /api/observations/{id}/likes`, `PUT`/`DELETE /api/observations/{id}/like`, `GET`/`POST /api/observations/{id}/commentaires`, `POST /api/observations/{id}/signalements` |
| Botanique | `PUT`/`DELETE /api/observations/{id}/espece`, `GET /api/botanique`, `POST /api/identification` (multipart) |
| Groupes | `POST`/`GET /api/groupes`, `POST /api/groupes/{id}/membres`, `GET /api/groupes/{id}/observations` |
| Notifications | `GET /api/notifications`, `POST /api/notifications/lues`, `POST /api/notifications/abonnements`, `POST`/`DELETE /api/fcm/jetons` |
| Itinéraire | `GET /api/itineraire` |

## Base de données

PostgreSQL, 13 tables définies dans `serveur/src/main/resources/schema.sql` :

- **Comptes** : `users`, `sessions`, `fcm_tokens`
- **Contenu** : `observations`, `species`
- **Interactions** : `likes`, `comments`, `reports`
- **Réseau social** : `follows`, `groups`, `group_memberships`
- **Notifications** : `notifications`, `notification_subscriptions`

Une observation porte `visibility` (`private` pour un brouillon, `public`, ou `group` avec `group_id`), un auteur (`author_id`), une espèce facultative (`species_id`) et des empreintes SHA-256 pour l'idempotence des envois. Les contraintes d'unicité empêchent les doublons d'adhésion, de suivi et de j'aime.

## Choix techniques

- **Idempotence des publications** : l'UUID est généré côté client avant l'envoi ; renvoyer le même contenu avec le même UUID met à jour le brouillon ou renvoie la publication existante (`200`) au lieu de créer un doublon.
- **Similarité en deux niveaux** :
  1. *Métadonnées botaniques* : même espèce (`espece`) puis même genre (`genre`), à partir de l'espèce GBIF associée.
  2. *Empreinte visuelle locale* (`EmpreinteImage`) : hash perceptuel dHash 64 bits (structure clair/sombre) + grille de couleurs moyennes 4 × 4, comparés par similarité pondérée (seuil 0,86). Les images uniformes sont ignorées pour éviter les faux rapprochements. Aucun modèle d'apprentissage ni appel externe n'est nécessaire ; l'empreinte est calculée à la demande sur la miniature et mise en cache.
- **Photo appareil photo** : fichier temporaire dans le cache privé de l'application, exposé à l'application appareil photo via `FileProvider` (`res/xml/chemins_fichiers.xml`), puis copié dans les fichiers privés lors de l'enregistrement. Aucune permission caméra supplémentaire n'est requise pour `ACTION_IMAGE_CAPTURE`.
- **Notifications de groupe** : une publication `group` notifie uniquement les membres du groupe (hors auteur), tandis qu'une publication `public` notifie les abonnés de l'auteur et les abonnements lieu/plante. Les brouillons ne notifient personne.
- **Mode anonyme et hors ligne** : SQLite conserve les observations locales ; l'identité anonyme des likes/commentaires/signalements est un identifiant d'appareil, sans compte.
- **Sécurité** : mots de passe hachés BCrypt, jetons de session stockés hachés, validation stricte des fichiers (taille, format JPEG/PNG, dimensions), noms de fichiers dérivés d'UUID, en-têtes `X-Content-Type-Options: nosniff`, secrets hors du dépôt.

## Sécurité, limites et pistes

- Les signalements sont stockés (`reports`) mais il n'existe pas encore d'interface d'administration pour les traiter.
- Les photos et audios du serveur de démonstration sont sur un disque éphémère (Render gratuit) ; pour la production, prévoir un stockage objet persistant.
- Pl@ntNet, GBIF, OSRM et Firebase sont facultatifs ou soumis à leurs propres quotas ; sans clé, les fonctionnalités correspondantes sont désactivées proprement.
- La similarité visuelle est volontairement légère (couleurs + structure) : elle ne remplace pas une identification botanique par modèle de vision.
- Le serveur Render gratuit s'endort après 15 minutes d'inactivité ; le premier appel peut être lent.

## Licence

Projet distribué sous licence [MIT](LICENSE). Copyright (c) 2026 **RABENARIVO Erica**.

Les photos du jeu de démonstration (`serveur/src/test/resources/photos/`) proviennent de Wikimedia Commons et restent soumises à leurs licences respectives (CC BY-SA 4.0, CC BY-SA 3.0, CC0), détaillées dans [CREDITS.md](serveur/src/test/resources/photos/CREDITS.md) ; elles ne sont pas couvertes par la licence MIT. Le logo et la charte graphique de **Flore Partage** appartiennent à leur auteur.

## Auteur

**RABENARIVO Erica**
