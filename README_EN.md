# Flore Partage

> [Version française](README.md) · Author: **RABENARIVO Erica**

Android application **(Java / XML)** for discovering and sharing plant photos, backed by a **Spring Boot** API and a **PostgreSQL** database. Each photo comes with a location (approximate or precise), an observation date or period, access directions, a description, an optional botanical species and an optional audio comment.

The app works in **anonymous mode** (browse, like, report, comment, sign up) or **signed-in mode** (publish publicly or to a group, sync drafts, follow members, receive notifications).

## Table of contents

- [Features](#features)
- [App preview](#app-preview)
- [Architecture overview](#architecture-overview)
- [UML diagrams](#uml-diagrams)
- [Installation and running](#installation-and-running)
- [Demo accounts](#demo-accounts)
- [Tests and checks](#tests-and-checks)
- [REST API](#rest-api)
- [Database](#database)
- [Technical choices](#technical-choices)
- [Security, limitations and roadmap](#security-limitations-and-roadmap)
- [License](#license)

## Features

### Browsing and search

- **Public feed**: list or grid view, paginated loading and shuffled order (seed) for a random discovery feed.
- **Map**: OpenStreetMap pins (osmdroid) with access to the detail screen.
- **Filters**: place, date or period, author, radius around a point, species or botanical genus.
- **Detail screen**: photo, information, species, comments (signed-in or anonymous), likes, reports, audio, following the author and route planning.
- **Similar photos**: same species, same genus, then a lightweight visual match (see [Technical choices](#technical-choices)).
- **Route**: server-side OSRM calculation, then opening in a mapping app (Android Intent).

### Publishing and sharing

- **Two ways to pick a photo**: from the gallery (`ACTION_OPEN_DOCUMENT`) or by taking a photo with the camera app (`ACTION_IMAGE_CAPTURE` + `FileProvider`). The preview is decoded off the main thread.
- **Information**: plant name, place, date or period, latitude/longitude (or phone location), approximate location, description, access directions.
- **Enrichment**: Pl@ntNet identification, GBIF species search and association, M4A audio comment.
- **Drafts**: saved locally in SQLite then synced to the server for a signed-in account; publishing is always an explicit action.
- **Groups**: create groups, join them and publish posts restricted to their members.

### Groups: create, join, enter

1. Sign in, then open the **Groupes** tab in the bottom navigation bar.
2. **Create**: type a name and tap **Créer le groupe**. The group is created, the creator is its owner and first member, and the group feed opens immediately.
3. **Join**: tap a group in the list and confirm **Rejoindre ce groupe**. Membership is saved and the group feed opens.
4. **Enter**: tap any joined group to open its feed; only members can read its posts.
5. **Publish to a group**: in **Nouvelle observation**, tap the destination button (default "Public") and choose the group. Visibility becomes `group` and only members can access the post.

### Interactions and social features

- **Anonymous**: browse public posts, like/unlike, report content, comment (identified by the device).
- **Signed in**: profile, member directory, follow/unfollow, follower and following counts.
- **Notifications**: posts from followed members, posts matching a followed place or plant, and posts from groups the user belongs to are listed in the app; FCM push notifications are optional. Drafts are never announced.

## App preview

| Home | Public feed — list |
| :---: | :---: |
| ![Home](docs/screenshots/01-accueil.png) | ![Public feed as a list](docs/screenshots/02-fil-public.png) |
| **Public feed — grid** | **Observation map** |
| ![Public feed as a grid](docs/screenshots/03-fil-public-grille.png) | ![OpenStreetMap map](docs/screenshots/04-carte.png) |
| **Search filters** | **Observation details** |
| ![Search filters](docs/screenshots/05-filtres.png) | ![Observation details](docs/screenshots/06-detail-observation.png) |
| **Comments and actions** | **Similar photos** |
| ![Comments and actions](docs/screenshots/07-commentaires.png) | ![Similar photos](docs/screenshots/08-photos-similaires.png) |
| **Route — choices** | **Computed route (OSRM)** |
| ![Route choices](docs/screenshots/09-itineraire.png) | ![Route on the map](docs/screenshots/10-itineraire-carte.png) |
| **Groups** | **Group feed** |
| ![Groups](docs/screenshots/11-groupes.png) | ![Group feed](docs/screenshots/12-fil-groupe.png) |
| **Notifications** | **New observation** |
| ![Notifications](docs/screenshots/13-notifications.png) | ![New observation](docs/screenshots/14-nouvelle-observation.png) |
| **Photo picked from the gallery** | **Photo taken with the camera** |
| ![Photo picked from the gallery](docs/screenshots/15-photo-galerie.png) | ![Photo taken with the camera](docs/screenshots/16-photo-appareil.png) |

Real screenshots taken on the Pixel 9 emulator (Android 17, API 37) with the app connected to the local server and demo dataset: 6 accounts, 2 groups, 10 posts illustrated with free Wikimedia Commons photos (see [credits](serveur/src/test/resources/photos/CREDITS.md)). Screenshots are resized to 540 px wide for the documentation.

## Architecture overview

| Layer | Technologies |
|---|---|
| Android app | Java 11, XML, AppCompat, ViewModel/LiveData, SQLite, osmdroid, ExifInterface, Firebase Messaging (optional) |
| Server API | Java 21, Spring Boot 4.2 (Web MVC, Data JPA), Spring Security Crypto (BCrypt) |
| Database | PostgreSQL (13 tables, initialised by `schema.sql`) |
| Media storage | JPEG photos and M4A audio files on server disk (ephemeral volume on Render) |
| External services | Pl@ntNet (identification), GBIF (botanical reference), OSRM / OpenStreetMap (route and map), Firebase Cloud Messaging (push) |

The APK contains no secrets: the Pl@ntNet key, PostgreSQL credentials and Firebase service account stay on the server. Tests and configuration are described in [DOCUMENTATION_TECHNIQUE.md](DOCUMENTATION_TECHNIQUE.md) (French).

## UML diagrams

Diagrams live in `docs/uml/` as PNG, PDF and PlantUML sources:

- **Components** — [PNG](docs/uml/01_composants.png) · [PDF](docs/uml/01_composants.pdf) · [PlantUML](docs/uml/01_composants.puml)

  ![Component diagram](docs/uml/01_composants.png)

- **App classes** — [PNG](docs/uml/02_classes_application.png) · [PDF](docs/uml/02_classes_application.pdf) · [PlantUML](docs/uml/02_classes_application.puml)

  ![Class diagram](docs/uml/02_classes_application.png)

- **Publication sequence** — [PNG](docs/uml/03_sequence_publication.png) · [PDF](docs/uml/03_sequence_publication.pdf) · [PlantUML](docs/uml/03_sequence_publication.puml)

  ![Publication sequence](docs/uml/03_sequence_publication.png)

Generated HTML Javadoc is not versioned (it is a build artefact): rebuild it with `./gradlew javadoc` at the repository root (output in `app/build/docs/javadoc/`) and `./gradlew javadoc` inside `serveur/` (output in `serveur/build/docs/javadoc/`).

## Installation and running

### 1. Android app

Prerequisites: recent Android Studio (AGP 9.4, `compileSdk 37`) or Android SDK command-line tools, and Android Studio's JDK (`JAVA_HOME`).

```bash
# Build the debug APK
./gradlew :app:assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk

# Build the release APK (signed with the debug key for demo purposes)
./gradlew :app:assembleRelease
# Output: app/build/outputs/apk/release/app-release.apk
```

On Windows, use `.\gradlew.bat` instead of `./gradlew`.

A demo APK is also available at the repository root: **`FlorePartage.apk`**.

- **Option A — phone**: install `FlorePartage.apk` (allow unknown sources).
- **Option B — Android Studio**: open the project folder, let Gradle sync, pick an emulator or device, then run the `app` configuration.
- The server address is configurable in the app under **Compte → Serveur** (or the **Paramètres serveur** screen). Test the connection, then save.
- The deployed demo server is `https://flore-partage-serveur.onrender.com` (`GET /api/etat`). The first request may take about a minute: Render's free tier sleeps after 15 minutes of inactivity.

### 2. Spring Boot server

Prerequisites: JDK 21 and PostgreSQL. The `serveur/` directory is a standalone Gradle project.

Create a role and the databases (one runtime database and one test database):

```sql
CREATE ROLE florepartage LOGIN PASSWORD 'florepartage';
CREATE DATABASE florepartage OWNER florepartage;
CREATE DATABASE florepartage_test OWNER florepartage;
```

Defaults (`serveur/src/main/resources/application.properties`): `jdbc:postgresql://localhost:5432/florepartage`, user and password `florepartage`. Environment variables can override everything:

| Variable | Purpose |
|---|---|
| `SPRING_DATASOURCE_URL` | PostgreSQL JDBC URL |
| `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` | Database credentials |
| `PLANTNET_API_KEY` | Pl@ntNet key (otherwise the identification route returns an explicit error) |
| `FIREBASE_CREDENTIALS` | Path to the Firebase service account JSON (otherwise push is disabled) |
| `SERVER_ADDRESS` / `PORT` | Listen address (`127.0.0.1:8080` locally; `0.0.0.0` on hosting platforms) |
| `DB_POOL` | Hikari pool size (default 5) |

The schema is applied on startup (`spring.sql.init.mode=always`, idempotent `schema.sql`). Run the server:

```bash
cd serveur
./gradlew bootJar
java -jar build/libs/flore-partage-serveur.jar
# On Windows, with automatic JAVA_HOME and local Pl@ntNet key detection:
./lancer-serveur.ps1
```

Check: `curl http://127.0.0.1:8080/api/etat` should return JSON containing `"service":"flore-partage"`.

To install the demo dataset (6 accounts, 8 follows, 2 groups and 10 posts with 9 GBIF species, likes and comments) once the server is running:

```powershell
cd serveur
./seed-demo.ps1
```

The script is idempotent: running it again updates existing posts without creating duplicates. It targets `http://127.0.0.1:8080` by default; the `-Serveur` option points it to another instance. Demo photos are versioned in `serveur/src/test/resources/photos/` with their credits and licences (Wikimedia Commons, not covered by the code's MIT licence).

Photos and audio files are written to `serveur/donnees/` (ignored by Git). `serveur/plantnet.local.properties` may contain `plantnet.api-key=YOUR_KEY`; it is not versioned.

### 3. Deployment

`render.yaml` describes a free Docker web service (`serveur/Dockerfile`) with root directory `serveur/`. Set `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `PLANTNET_API_KEY` and optionally `FIREBASE_CREDENTIALS` in Render. Render's free disk is ephemeral, so uploaded photos and audio are lost on redeploy; PostgreSQL data stays in Neon.

## Demo accounts

Created by `serveur/seed-demo.ps1`:

| Username | Email | Password |
|---|---|---|
| Camille, Lucas, Ines, Noah, Jade, Hugo | `camille@flore.test`, `lucas@flore.test`, etc. | `FlorePartage2026!` |

The demo dataset also includes 2 groups ("Botanistes du Peyrou" and "Herbiers méditerranéens"), 8 follows, 10 observations, 30 likes and 13 comments.

## Tests and checks

### Server (63 JUnit / Spring Boot tests)

Integration tests use the `florepartage_test` database and truncate tables before each test (`SupportTest`).

```bash
cd serveur
# Linux / macOS
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/florepartage_test ./gradlew test
# Windows PowerShell
$env:SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:5432/florepartage_test"
.\gradlew.bat test
```

Coverage includes: accounts and sessions, search criteria, observations (validation, idempotency, drafts, filters), groups, interactions (likes, comments, reports), follows and notifications (public, place/plant, groups), species and external clients (mocked Pl@ntNet, GBIF, OSRM), and similarity (metadata + visual fingerprint).

### Android app

```bash
./gradlew :app:compileDebugJavaWithJavac
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
./gradlew :app:lintDebug
```

Latest check: debug and release Java compilation, `assembleDebug`, `assembleRelease`, `lintDebug` (success, non-blocking warnings), all 63 server tests green, and real flows on an API 37 emulator, including the gallery and the camera.

## REST API

Main routes (JSON responses and errors; signed-in routes use `Authorization: Bearer <token>`):

| Area | Routes |
|---|---|
| Health | `GET /api/etat` |
| Accounts | `POST /api/comptes`, `POST /api/session`, `GET /api/compte`, `DELETE /api/session` |
| Profiles and follows | `GET /api/comptes`, `GET /api/comptes/{id}`, `POST`/`DELETE /api/comptes/{id}/suivre`, `GET /api/comptes/{id}/abonnes`, `GET /api/comptes/{id}/abonnements` |
| Observations | `PUT /api/observations/{id}` (multipart), `GET /api/mes-observations`, `POST /api/observations/{id}/publier`, `GET /api/observations` (filters), `GET`/`DELETE /api/observations/{id}`, `GET /api/observations/{id}/similaires`, `GET /api/observations/{id}/photo`, `/miniature`, `/audio`, `GET /api/carte`, `GET /api/nouveautes` |
| Interactions | `GET /api/observations/{id}/likes`, `PUT`/`DELETE /api/observations/{id}/like`, `GET`/`POST /api/observations/{id}/commentaires`, `POST /api/observations/{id}/signalements` |
| Botany | `PUT`/`DELETE /api/observations/{id}/espece`, `GET /api/botanique`, `POST /api/identification` (multipart) |
| Groups | `POST`/`GET /api/groupes`, `POST /api/groupes/{id}/membres`, `GET /api/groupes/{id}/observations` |
| Notifications | `GET /api/notifications`, `POST /api/notifications/lues`, `POST /api/notifications/abonnements`, `POST`/`DELETE /api/fcm/jetons` |
| Route | `GET /api/itineraire` |

## Database

PostgreSQL, 13 tables defined in `serveur/src/main/resources/schema.sql`:

- **Accounts**: `users`, `sessions`, `fcm_tokens`
- **Content**: `observations`, `species`
- **Interactions**: `likes`, `comments`, `reports`
- **Social**: `follows`, `groups`, `group_memberships`
- **Notifications**: `notifications`, `notification_subscriptions`

An observation carries `visibility` (`private` for a draft, `public`, or `group` with `group_id`), an author (`author_id`), an optional species (`species_id`) and SHA-256 hashes for idempotent uploads. Unique constraints prevent duplicate memberships, follows and likes.

## Technical choices

- **Idempotent publishing**: the UUID is generated client-side before sending; resending the same content with the same UUID updates the draft or returns the existing post (`200`) instead of creating a duplicate.
- **Two-level similarity**:
  1. *Botanical metadata*: same species (`espece`) then same genus (`genre`), based on the associated GBIF species.
  2. *Local visual fingerprint* (`EmpreinteImage`): 64-bit dHash perceptual hash (light/dark structure) + 4 × 4 mean colour grid, compared with a weighted similarity score (threshold 0.86). Uniform images are ignored to avoid false matches. No machine-learning model or external call is required; the fingerprint is computed on demand from the thumbnail and cached.
- **Camera photo**: a temporary file in the app's private cache, exposed to the camera app through `FileProvider` (`res/xml/chemins_fichiers.xml`), then copied to private app files on save. No extra camera permission is required for `ACTION_IMAGE_CAPTURE`.
- **Group notifications**: a `group` post notifies only the group members (excluding the author), whereas a `public` post notifies the author's followers and place/plant subscriptions. Drafts notify nobody.
- **Anonymous and offline mode**: SQLite keeps local observations; anonymous likes/comments/reports use a device identifier without an account.
- **Security**: BCrypt password hashing, hashed session tokens, strict file validation (size, JPEG/PNG, dimensions), UUID-based file names, `X-Content-Type-Options: nosniff` headers and no secrets in the repository.

## Security, limitations and roadmap

- Reports are stored (`reports`) but there is no admin UI to process them yet.
- Photos and audio on the demo server use ephemeral storage (Render free tier); use persistent object storage for production.
- Pl@ntNet, GBIF, OSRM and Firebase are optional or subject to their own quotas; without a key the related features fail gracefully.
- Visual similarity is intentionally lightweight (colour + structure); it does not replace botanical identification with a vision model.
- Render's free server sleeps after 15 minutes of inactivity; the first call may be slow.

## License

Distributed under the [MIT](LICENSE) licence. Copyright (c) 2026 **RABENARIVO Erica**.

Demo photos (`serveur/src/test/resources/photos/`) come from Wikimedia Commons and remain under their respective licences (CC BY-SA 4.0, CC BY-SA 3.0, CC0), listed in [CREDITS.md](serveur/src/test/resources/photos/CREDITS.md); they are not covered by the MIT licence. The **Flore Partage** logo and visual identity belong to their author.

## Author

**RABENARIVO Erica**
