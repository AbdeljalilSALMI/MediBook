# MediBook

Annuaire médical marocain en français. Le Sprint 1 couvre MB-7 à MB-11. MB-28 prépare les 21 histoires utilisateur en base. Le code couvre aussi l’inscription des médecins, leur validation par l’administration, les disponibilités et les rendez-vous.

## Prérequis

- JDK 21 avec JAVA_HOME et java dans le PATH. Maven 3.9 via le lanceur de backend ou une installation locale.
- Node.js 22.12+ et npm.
- PostgreSQL 17 ou 18, avec btree_gist, ou Docker Compose pour PostgreSQL 17.
- Ports usuels 5432 (PostgreSQL), 8080 (Spring Boot 3.5) et 5173 (React 19 avec Vite).

## Démarrage sous PowerShell

### 1. Configuration à la racine

Sur une nouvelle copie du dépôt, exécuter `if (!(Test-Path .env)) { Copy-Item .env.example .env }`. Remplir les valeurs vides avec des secrets locaux distincts. Pour générer une valeur aléatoire, utiliser par exemple `node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"`. Ne pas versionner le fichier .env. Il est chargé comme fichier de propriétés depuis la racine ou depuis backend. Les variables système priment.

| Variable | Usage |
|---|---|
| DB_URL | jdbc:postgresql://localhost:5432/medibook_db |
| DB_USERNAME | medibook_user |
| DB_PASSWORD | Mot de passe PostgreSQL, aussi utilisé par Compose à l’initialisation |
| JWT_SECRET | Secret aléatoire, minimum 32 octets. Générer 32 octets aléatoires encodés en hexadécimal |
| DEMO_EMAIL et DEMO_PASSWORD | Patient de démonstration. E-mail fictif et mot de passe de 8 caractères minimum, 72 octets maximum |
| TEST_DB_URL | URL JDBC de la base dédiée medibook_test, avec les mêmes identifiants |
| FRONTEND_URL | Origine CORS exacte, par défaut http://localhost:5173 |
| VITE_API_URL | Facultatif, dans frontend/.env uniquement. Par défaut http://localhost:8080/api. Ne jamais y mettre de secret |

### 2. Base de données

Avec Docker, sur un port 5432 libre, exécuter à la racine du dépôt

```powershell
docker compose up -d --wait
docker compose exec postgres createdb -U medibook_user medibook_test
```

Créer la base de test une seule fois. Le volume pgdata persiste après `docker compose stop`. Pour une installation locale, suivre [la procédure PostgreSQL](docs/database.md).

**Sur le poste de développement initial**, une instance séparée a été initialisée dans .local/pg sur 55432 afin de laisser intact le service existant sur 5432. Les deux bases existent déjà. Conserver le fichier .env local. Pour relancer cette instance si elle est arrêtée, depuis la racine

```powershell
& 'C:\Program Files\PostgreSQL\18\bin\pg_ctl.exe' -D .local/pg -l .local/server.log -o "-p 55432" start
```

### 3. API

Sous Windows, si JAVA_HOME désigne un autre JDK, inscrire le chemin absolu du JDK 21 (sans guillemets ni suffixe `\bin`) dans `backend/.mvn/java-home.local`. Ce fichier ignoré par Git s’applique uniquement à `mvnw.cmd`. Depuis `backend`, vérifier avec `.\mvnw.cmd -v`. Dans IntelliJ, sélectionner le JDK du projet (21) pour l’import et l’exécution Maven.

```powershell
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Sous Linux ou macOS, utiliser `sh mvnw` à la place de `.\mvnw.cmd`. Maven installé permet aussi d’utiliser `mvn`. Flyway applique les migrations avant la validation Hibernate. Le profil dev explicite initialise une base sans utilisateurs ni spécialités. Les profils prod et production excluent le peuplement. Utiliser une base distincte en production et omettre dev.

Le jeu fictif contient 15 médecins, 8 spécialités, 5 patients, 3 secrétaires, 1 administrateur, des horaires, absences, rendez-vous, historiques et notifications. Pour tester, ouvrir Connexion et saisir DEMO_EMAIL et DEMO_PASSWORD du premier lancement. Modifier .env ensuite ne change pas le compte déjà créé. Les autres mots de passe sont aléatoires. Les quatre rôles peuvent se connecter et chacun arrive dans son espace : mes rendez-vous pour un patient, disponibilités pour un médecin, secrétariat et administration pour les deux autres.

### 4. Interface dans un autre terminal

```powershell
cd frontend
npm.cmd ci
npm.cmd run dev
```

Ouvrir [MediBook](http://localhost:5173). Les médecins sont consultables sans connexion. Le JWT HS256 expire après 30 minutes. Un rechargement ou une déconnexion efface la session en mémoire. Pour créer le bundle, utiliser `npm.cmd run build`. Sur Unix, utiliser npm.

## Comptes médecins et administration

Le formulaire d’inscription propose « Patient » ou « Médecin ». Une demande médecin crée un compte fermé : pas de connexion et pas d’affichage dans l’annuaire tant que l’administrateur ne l’a pas acceptée. Le tableau de bord (`/admin`) permet d’accepter ou refuser les demandes, de désactiver ou réactiver un médecin et de consulter les patients inscrits.

Pour disposer d’un administrateur dont vous connaissez le mot de passe, renseigner `ADMIN_EMAIL` et `ADMIN_PASSWORD` (8 caractères minimum) dans `.env`, avec une adresse non utilisée, puis redémarrer l’API en profil dev.

| Méthode | Route | Rôle |
|---|---|---|
| POST | /api/auth/register-doctor | Public. Demande de compte médecin |
| GET | /api/admin/stats, /api/admin/doctors, /api/admin/patients | ADMIN |
| POST | /api/admin/doctors/{id}/approve, reject, disable, enable | ADMIN |

## API et validation

[Swagger UI](http://localhost:8080/swagger-ui/index.html) · [OpenAPI JSON](http://localhost:8080/v3/api-docs)

| Méthode | Route | Résultat |
|---|---|---|
| POST | /api/auth/register | firstName, lastName, email, phone, password. 201, 400 ou 409 |
| POST | /api/auth/login | email et password. JWT dans token et rôles du compte dans roles, ou erreur 401 |
| GET | /api/auth/me | Compte patient avec Authorization Bearer. 401 si absent ou invalide |
| GET | /api/doctors | content, totalPages, totalElements. page à partir de 0, size de 1 à 100 (6 par défaut), name et specialtyId facultatifs |
| GET | /api/specialties | Spécialités actives |
| GET | /api/doctors/{id} | doctor, biography, professionalAddress. 404 si absent ou inactif |

Dans Swagger, copier uniquement la valeur token dans Authorize. Les erreurs exposent status, message et errors. Pour Postman, importer [la collection](docs/MediBook.postman_collection.json) et lancer les requêtes dans l’ordre via Collection Runner sur une base de démonstration. Chaque exécution crée un patient fictif supplémentaire.

## Tests

Dans backend, avec une base medibook_test dédiée, vide de données métier, exécuter `.\mvnw.cmd verify`. Les tests Spring Boot utilisent le profil test, appliquent Flyway et annulent les transactions de test. Ne jamais cibler une base de production. Pour ce poste, si TEST_DB_URL est absent de .env, définir `$env:TEST_DB_URL='jdbc:postgresql://localhost:55432/medibook_test'` avant la commande. Les tests unitaires Mockito seuls s’exécutent avec `.\mvnw.cmd test "-Dtest=DirectoryTest"`.

Le [script SQL](docs/verify.sql) vérifie les contraintes sur la base de démonstration. Les commandes et les règles d’intégrité sont détaillées dans [database.md](docs/database.md).

## Structure et conception

- backend/src/main/java/com/medibook regroupe les contrôleurs, services, dépôts, DTO, conversions, entités, énumérations, sécurité, configuration et erreurs.
- backend/src/main/resources/db/migration contient V1 à V11. Les tests sont dans backend/src/test.
- frontend/src regroupe pages, composants, navigation, styles, contexte de session, hooks et client Axios. Les portraits fictifs sont dans frontend/public.
- docs contient les [critères du sprint](docs/sprint-1.md), le [diagramme de classes](docs/classes.mmd), le [schéma ER](docs/database-schema.mmd) et le [dictionnaire](docs/data-dictionary.md).

```mermaid
flowchart LR
    A[Navigateur React et Tailwind] --> B[Axios et JWT en mémoire]
    B -->|HTTP JSON| C[CORS et Spring Security]
    C --> D[Contrôleurs REST]
    D --> E[Services et DTO]
    E --> F[Spring Data JPA et EntityManager]
    F --> G[(PostgreSQL)]
    H[Flyway V1 à V11] --> G
    I[DevData profil dev] --> G
    E --> J[BCrypt et JWT]
```
