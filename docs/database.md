# MB-28 · PostgreSQL

[Diagramme ER](database-schema.mmd) · [Dictionnaire](data-dictionary.md) · [Classes](classes.mmd)

## Installation

À la racine, renseigner `.env` selon le README puis lancer `docker compose up -d --wait`. L’image initialise medibook_db et medibook_user sur volume neuf. Le mot de passe du volume existant reste inchangé.

Pour PostgreSQL local, se connecter avec un administrateur via `psql -U postgres -d postgres`. Vérifier les rôles avec `\du` et les bases avec `\l`. Exécuter uniquement les étapes manquantes.

```sql
CREATE ROLE medibook_user LOGIN;
\password medibook_user
CREATE DATABASE medibook_db OWNER medibook_user;
CREATE DATABASE medibook_test OWNER medibook_user;
```

Le propriétaire doit pouvoir installer btree_gist. Sinon faire installer cette extension par l’administrateur dans chaque base. Démarrer Spring Boot pour appliquer V1–V11. Ne jamais réécrire une migration appliquée. Hibernate valide les types au démarrage. La table technique flyway_schema_history s’ajoute aux 14 tables métier.

## Consultation

- En ligne de commande, utiliser `psql -h localhost -p 5432 -U medibook_user -d medibook_db`, puis `\dt public.*`, `\d+ appointments` et `\di`.
- Dans IntelliJ, ouvrir Database → + → Data Source → PostgreSQL. Dans pgAdmin, choisir Register → Server → Connection. Saisir localhost, le port de DB_URL, medibook_db, medibook_user et le mot de passe local. Tester, puis ouvrir Schemas → public → Tables. Les clés figurent sous Constraints et les index sous Indexes.
- Pour l’instance isolée de ce poste, remplacer 5432 par 55432. Le script `psql -h localhost -p 55432 -U medibook_user -d medibook_db -v ON_ERROR_STOP=1 -f docs/verify.sql` cible uniquement les données de démonstration. Les écritures sont annulées, les séquences peuvent avancer.

## Règles et évolution

US01–05 et US17–18 utilisent les comptes, profils et spécialités. US06–16 et US19 reposent sur les affectations, horaires, blocages, rendez-vous et historiques. US20 utilise les notifications. US21 repose sur les rôles et le journal administratif.

Les références ne suppriment aucun historique en cascade. Désactiver les comptes et profils. Les associations ont des clés composites. V9 fournit les quatre rôles dans tous les environnements. Aucun compte de démonstration n’est créé par Flyway.

Les exclusions GiST portent sur les statuts PENDING et CONFIRMED. Deux intervalles [début, fin[ contigus sont permis. Chaque réservation future devra, dans une transaction, verrouiller le médecin selon une convention partagée avec les modifications du planning, vérifier les horaires locaux Africa/Casablanca, la durée, la validité et les blocages, copier le tarif courant dans appointments, puis enregistrer le changement et son historique. Traiter les conflits GiST et de version. Ces opérations métier restent à développer. Les plages récurrentes peuvent être multiples par jour.

## Index et exclusions de V8

Les clés primaires et les contraintes uniques créent déjà leurs index. L’index fonctionnel sur lower(email) est utilisé par la recherche du compte.

```sql
create extension if not exists btree_gist;
create unique index users_email_ci on users(lower(email));
create index idx_doctors_specialty_id on doctors(specialty_id);
create index idx_doctors_city on doctors(city);
create index idx_doctors_id on doctors(id) where active;
create index idx_availabilities_doctor_id on availabilities(doctor_id,day_of_week);
create index idx_appointments_doctor_id on appointments(doctor_id,start_datetime);
create index idx_appointments_patient_id on appointments(patient_id,start_datetime);
create index idx_appointments_status on appointments(status);
create index idx_blocked_periods_doctor_id on blocked_periods(doctor_id,start_datetime);
create index idx_notifications_user_id on notifications(user_id,is_read);
create index idx_appointment_history_appointment_id on appointment_history(appointment_id,created_at);
create index idx_doctor_secretaries_secretary_id on doctor_secretaries(secretary_id);
alter table appointments add constraint doctor_no_overlap
    exclude using gist (doctor_id with =, tstzrange(start_datetime,end_datetime,'[)') with &&)
    where (status in ('PENDING','CONFIRMED'));
alter table appointments add constraint patient_no_overlap
    exclude using gist (patient_id with =, tstzrange(start_datetime,end_datetime,'[)') with &&)
    where (status in ('PENDING','CONFIRMED'));
```

```mermaid
erDiagram
    users {
        bigint id PK
        varchar first_name 
        varchar last_name 
        varchar email 
        varchar password_hash 
        varchar phone 
        boolean enabled 
        timestamptz created_at 
        timestamptz updated_at 
    }
    roles {
        bigint id PK
        varchar name UK
        text description 
    }
    user_roles {
        bigint user_id PK, FK
        bigint role_id PK, FK
    }
    patients {
        bigint id PK
        bigint user_id FK, UK
        date date_of_birth 
        varchar gender 
        varchar address 
        varchar city 
    }
    specialties {
        bigint id PK
        varchar name UK
        text description 
        boolean active 
        timestamptz created_at 
    }
    doctors {
        bigint id PK
        bigint user_id FK, UK
        bigint specialty_id FK
        text biography 
        varchar professional_address 
        varchar city 
        numeric consultation_price 
        integer years_of_experience 
        varchar profile_image 
        integer consultation_duration_minutes 
        boolean active 
        timestamptz created_at 
        timestamptz updated_at 
    }
    secretaries {
        bigint id PK
        bigint user_id FK, UK
        boolean active 
    }
    doctor_secretaries {
        bigint doctor_id PK, FK
        bigint secretary_id PK, FK
        timestamptz assigned_at PK
    }
    availabilities {
        bigint id PK
        bigint doctor_id FK
        integer day_of_week 
        time start_time 
        time end_time 
        integer slot_duration_minutes 
        date valid_from 
        date valid_until 
        boolean active 
        timestamptz created_at 
        timestamptz updated_at 
    }
    blocked_periods {
        bigint id PK
        bigint doctor_id FK
        timestamptz start_datetime 
        timestamptz end_datetime 
        varchar reason 
        bigint created_by FK
        timestamptz created_at 
    }
    appointments {
        bigint id PK
        bigint patient_id FK
        bigint doctor_id FK
        timestamptz start_datetime 
        timestamptz end_datetime 
        varchar status 
        numeric consultation_price 
        bigint created_by FK
        bigint cancelled_by FK
        varchar cancellation_reason 
        timestamptz confirmed_at 
        timestamptz cancelled_at 
        timestamptz created_at 
        timestamptz updated_at 
        bigint version 
    }
    appointment_history {
        bigint id PK
        bigint appointment_id FK
        bigint changed_by FK
        varchar action 
        varchar old_status 
        varchar new_status 
        timestamptz old_start_datetime 
        timestamptz new_start_datetime 
        timestamptz old_end_datetime 
        timestamptz new_end_datetime 
        text reason 
        timestamptz created_at 
    }
    notifications {
        bigint id PK
        bigint user_id FK
        bigint appointment_id FK
        varchar type 
        varchar channel 
        varchar title 
        text message 
        varchar status 
        boolean is_read 
        timestamptz sent_at 
        timestamptz created_at 
    }
    audit_logs {
        bigint id PK
        bigint user_id FK
        varchar action 
        varchar entity_type 
        bigint entity_id 
        jsonb details 
        timestamptz created_at 
    }
    users ||--o{ user_roles : user_id
    roles ||--o{ user_roles : role_id
    users ||--o| patients : user_id
    users ||--o| doctors : user_id
    specialties ||--o{ doctors : specialty_id
    users ||--o| secretaries : user_id
    doctors ||--o{ doctor_secretaries : doctor_id
    secretaries ||--o{ doctor_secretaries : secretary_id
    doctors ||--o{ availabilities : doctor_id
    doctors ||--o{ blocked_periods : doctor_id
    users ||--o{ blocked_periods : created_by
    patients ||--o{ appointments : patient_id
    doctors ||--o{ appointments : doctor_id
    users ||--o{ appointments : created_by
    users |o--o{ appointments : cancelled_by
    appointments ||--o{ appointment_history : appointment_id
    users ||--o{ appointment_history : changed_by
    users ||--o{ notifications : user_id
    appointments |o--o{ notifications : appointment_id
    users |o--o{ audit_logs : user_id
```
