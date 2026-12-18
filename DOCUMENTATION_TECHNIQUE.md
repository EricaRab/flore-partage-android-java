# Documentation technique — Flore Partage

> Auteur : **RABENARIVO Erica** · Version française du README : [README.md](README.md) · [English README](README_EN.md)

Ce document décrit les trois diagrammes UML du projet (`docs/uml/`, sources PlantUML et versions PNG/PDF), le jeu de démonstration et les choix de conception qui les accompagnent. Les captures réelles de l'application sont dans `docs/screenshots/` et présentées dans le [README](README.md#aperçu-de-lapplication).

## 1. Composants

![Diagramme de composants](docs/uml/01_composants.png)

L'application Android est découpée en couches : les activités pilotent les ViewModels (LiveData), qui passent par `ServeurApi` pour le réseau et `BaseObservations` pour SQLite. Les photos, l'audio et les notifications ont leurs propres composants. La prise de photo avec l'application appareil photo passe par un fichier temporaire du cache exposé avec `FileProvider` (`res/xml/chemins_fichiers.xml`), puis la même chaîne de lecture et de compression que la galerie.

Le serveur Spring Boot est un programme séparé : les contrôleurs REST reçoivent les requêtes, les services appliquent les règles, puis écrivent dans PostgreSQL et sur le disque. Pl@ntNet, GBIF et OSRM sont appelés depuis le serveur ; Android ne télécharge que les tuiles OpenStreetMap de la carte.

Ce découpage garde les clés d'API et la base hors de l'APK, avec un seul point d'entrée HTTP vers les données partagées.

## 2. Classes de l'application

![Classes principales de l'application](docs/uml/02_classes_application.png)

Six paquets : présentation, ViewModels, données locales, réseau et modèle public, fichiers, notifications push. Le diagramme montre la direction des dépendances :

- les activités délèguent aux ViewModels pour les flux principaux ; les écrans de détail, de liste locale, de notifications et de réseau appellent aussi `ServeurApi` ou `BaseObservations`, faute d'écran assez complexe pour justifier un ViewModel ;
- les ViewModels métier (`EnregistrementViewModel`, `PublicationServeurViewModel`, `FilPublicViewModel`) utilisent `BaseObservations`, `ServeurApi` et les classes de fichiers ; `CompteViewModel` et `BotaniqueViewModel` complètent l'écran compte et la fiche botanique ;
- `ServeurApi` s'appuie sur `SessionUtilisateur` pour le jeton et construit les modèles publics (`ObservationPublique`, `CommentairePublic`, `ProfilPublic`, `NotificationPublique`, `GroupePublic`, `SimilairePublic`).

`Observation` contient une `InformationsObservation` (les champs saisis) : la composition est marquée par un losange plein, car l'une n'existe pas sans l'autre. `ObservationPublique` reprend la même structure, avec en plus l'auteur, l'espèce et l'audio. Les associations portent leur multiplicité, les dépendances sont en pointillés.

## 3. Séquence de publication

![Séquence de publication](docs/uml/03_sequence_publication.png)

La publication se fait en deux temps.

1. **Enregistrement local** : `EnregistrementViewModel` copie et compresse la photo, `BaseObservations` crée la ligne locale. Si un compte est connecté, le même contenu part au serveur en brouillon (`PUT /api/observations/{uuid}` avec `brouillon=true`, visibilité `private`) et reste lisible depuis un autre appareil du compte : c'est le fragment `opt` du diagramme.
2. **Publication** : « Publier » envoie `PUT /api/observations/{uuid}` en multipart (ou `POST /api/observations/{id}/publier` pour un brouillon déjà stocké) ; le serveur valide, déduit l'auteur de la session, enregistre la photo puis l'observation. Le groupe cible est facultatif (`groupe`), de même que l'audio.

L'UUID est choisi **avant** l'envoi : en cas de reprise réseau, le serveur répond `200` sur la publication existante au lieu d'en créer une seconde. La photo peut venir de la galerie ou de l'appareil photo ; dans les deux cas elle est copiée dans les fichiers privés de l'application avant l'envoi.

## 4. Modèle de données

PostgreSQL, 13 tables définies dans `serveur/src/main/resources/schema.sql` :

- **comptes** : `users`, `sessions`, `fcm_tokens` ;
- **contenu** : `observations` (publications et brouillons, distingués par `visibility`), `species` ;
- **interactions** : `likes`, `comments`, `reports` ;
- **réseau social** : `follows`, `groups`, `group_memberships` ;
- **notifications** : `notifications`, `notification_subscriptions` (lieu et plante suivis).

Une observation est liée à son auteur (`author_id`), à une espèce (`species_id`) et éventuellement à un groupe (`group_id`). `visibility` vaut `private` (brouillon), `public` ou `group`. Les relations plusieurs-à-plusieurs passent par des tables de jointure avec contrainte d'unicité. `comments.author_id` est facultatif pour permettre les commentaires anonymes identifiés par `device_id` (migration idempotente en fin de `schema.sql`).

## 5. Réseau social, groupes et notifications

Le suivi est orienté : `follows(follower_id, followed_id)`, unicité et interdiction de se suivre soi-même. L'application expose l'annuaire (`GET /api/comptes`), la fiche publique et `POST` / `DELETE /api/comptes/{id}/suivre`. La fiche renvoie les compteurs (abonnés, abonnements, publications) et l'état `suivi`.

Les groupes sont stockés dans `groups` (nom, propriétaire) et `group_memberships` (unicité `(group_id, user_id)`). `GroupesService` gère la création (le créateur devient membre), l'adhésion idempotente, le contrôle d'appartenance et la liste des publications d'un groupe. Côté application, l'onglet **Groupes** permet de créer, rejoindre puis ouvrir directement le fil du groupe ; le formulaire de publication permet de choisir la destination (public ou groupe rejoint). Un groupe n'a pas de code d'invitation : tout compte connecté voit la liste des groupes et peut demander à rejoindre un groupe existant.

À chaque publication, `ObservationsService` appelle `NotificationsService.annoncerPublication` :

- **publication publique** : une ligne `notifications` par abonné de l'auteur, et par compte abonné au lieu ou à la plante ;
- **publication de groupe** : une ligne par membre du groupe, à l'exclusion de l'auteur ; les abonnés de l'auteur qui ne sont pas membres ne reçoivent rien et ne peuvent pas lire la publication ;
- **brouillon** : aucune notification.

L'application relit `GET /api/notifications` (50 dernières, non-lues comptées), ouvre la publication dans `DetailPublicActivity`, puis marque la liste lue avec `POST /api/notifications/lues`.

Le push FCM suit le même chemin : `PushService` envoie la notification via Firebase Admin aux jetons `fcm_tokens` des destinataires ; la donnée `observationId` ouvre la bonne publication. Le service reste facultatif : sans compte de service Firebase, le serveur démarre et les notifications restent lisibles dans l'application.

## 6. Recherche par similarité

`GET /api/observations/{id}/similaires` renvoie des résultats ordonnés avec une raison :

1. `espece` : même espèce GBIF associée ;
2. `genre` : même genre GBIF ;
3. `image` : photo visuellement proche, sans correspondance botanique préalable.

Le rapprochement visuel (`EmpreinteImage`) est volontairement léger et explicable :

- échantillonnage de la miniature en 64 × 64 pixels ;
- **dHash 64 bits** : comparaison des luminances moyennes de 9 × 8 cases voisines, robuste aux petites variations de luminosité ;
- **grille de couleurs 4 × 4** : moyenne RVB de 16 zones, normalisée entre 0 et 1 ;
- score = `0,55 × similarité de structure + 0,45 × similarité de couleurs`, seuil de rapprochement `0,86` ;
- les images uniformes (écart-type des canaux RVB inférieur à 8) sont ignorées, ce qui évite de rapprocher deux photos de fond uni ;
- l'empreinte est calculée à la demande sur la miniature, mise en cache par `PhotosServeur`, et invalidée à l'enregistrement ou à la suppression ;
- aucun appel réseau ni modèle d'apprentissage n'est nécessaire.

Les tests `SimilairesServiceTest` vérifient l'ordre espèce/genre, le rapprochement de deux images semblables et l'absence de faux positif sur une image uniforme ou différente.

## 7. Jeu de démonstration et captures

`serveur/seed-demo.ps1` installe un jeu de démonstration complet par l'API REST, sans accès direct à la base :

- **6 comptes** : Camille, Lucas, Ines, Noah, Jade et Hugo (`prenom@flore.test`, mot de passe commun `FlorePartage2026!`) ;
- **8 abonnements** entre comptes et **4 abonnements** de notifications (lieu ou plante) ;
- **2 groupes** : *Botanistes du Peyrou* (créé par Camille) et *Herbiers méditerranéens* (créé par Ines), chacun avec 6 membres ;
- **10 observations** : 6 publiques et 4 réservées aux groupes, réparties sur Montpellier et la Gardiole, avec **9 espèces GBIF** associées, **30 likes** et **13 commentaires**.

Le script est **idempotent** : les comptes existants se reconnectent, les groupes, adhésions et abonnements sont réutilisés, une publication dont le contenu a changé est supprimée puis republiée par son auteur (`409` → `DELETE` → `PUT`), les likes sont posés par `PUT` et les commentaires ne sont créés que s'ils n'existent pas déjà (même auteur et même texte). Il accepte `-Serveur` pour cibler une autre instance que `http://127.0.0.1:8080`.

Les **10 photos** du jeu de démonstration sont versionnées dans `serveur/src/test/resources/photos/` (une photo par espèce principale, deux pour la lavande). Elles proviennent de Wikimedia Commons, ont été redimensionnées à 1280 px de large au maximum et restent sous leurs licences respectives (CC BY-SA 4.0, CC BY-SA 3.0, CC0), listées avec leurs auteurs et sources dans `CREDITS.md` et `credits.json`. Elles ne sont pas couvertes par la licence MIT du code.

Les **16 captures** de `docs/screenshots/` ont été prises sur l'émulateur Pixel 9 (Android 17, API 37) avec l'APK connecté au serveur local et ce jeu de démonstration, puis redimensionnées à 540 px de large. Elles couvrent l'accueil, le fil public en liste et en grille, la carte OpenStreetMap, les filtres, le détail d'une observation, ses commentaires, les photos similaires, le choix et le calcul d'itinéraire OSRM, les groupes, le fil d'un groupe, les notifications et la création d'observation. Les deux parcours photo ont été testés réellement : **galerie** (`ACTION_OPEN_DOCUMENT`) et **appareil photo** (`ACTION_IMAGE_CAPTURE` + `FileProvider`), ce dernier affichant la photo prise dans l'aperçu de l'application.

## 8. Choix de conception

| Choix | Raison |
|---|---|
| Java + XML, API 24 | Modèle du cours, large couverture d'appareils. |
| PostgreSQL + Spring Data JPA | Filtres et tests d'intégration simples. |
| UUID créé par le client | Réessayer sans créer de doublon. |
| SQLite avec colonne `compte` | Mode anonyme et hors ligne, brouillons isolés par compte. |
| Galerie + appareil photo (`FileProvider`) | Répond au besoin de prise de vue sans permission caméra superflue ni exposition d'un fichier privé. |
| Similarité botanique + empreinte visuelle locale | Résultats utiles même sans espèce associée, sans coût d'API ni modèle lourd. |
| Notifications de groupe limitées aux membres | Cohérent avec la confidentialité des publications `visibility = group`. |
| Secrets hors dépôt et hors APK | Bonne hygiène de sécurité pour un dépôt public. |

## 9. Vérifications

- **Serveur** : `63` tests JUnit/Spring Boot au vert (`14` suites, `0` échec, `0` erreur) exécutés sur la base PostgreSQL `florepartage_test` ;
- **Android** : compilation Java debug et release, `assembleDebug`, `assembleRelease` et `lintDebug` réussis (avertissements non bloquants) ;
- **APK de démonstration** : `FlorePartage.apk` reconstruit depuis la variante release (`versionName 0.16`, `versionCode 16`, signature APK v2 vérifiée), installé sur l'émulateur API 37 ;
- **Parcours réels sur émulateur** : connexion, fil public en liste et en grille, filtres, détail, photos similaires (même espèce), itinéraire OSRM, groupes et fil de groupe, notifications, création d'observation avec photo choisie dans la galerie puis photo prise avec l'appareil photo ;
- **Serveur Render** : `GET /api/etat` et `POST /api/session` répondent `200`, l'APK release s'y connecte et charge le fil public ; le jeu de démonstration y a été réinstallé (2 groupes, 10 publications, photo servie en `200`, similarité lavande → même espèce). Le disque Render restant éphémère, les médias envoyés peuvent disparaître lors d'un redéploiement.
