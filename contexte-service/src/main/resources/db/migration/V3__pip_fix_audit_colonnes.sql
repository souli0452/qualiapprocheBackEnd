-- =============================================================================
-- V3 : Alignement des colonnes d'audit PIP avec AuditEntity
-- AuditEntity utilise : created_by_id varchar, update_by_id varchar,
--   update_at, current_user_full_name, current_user_email, current_user_structure
-- =============================================================================

-- ===== TABLES V1 : corriger le type (UUID -> varchar) et le nom (fullname -> full_name) =====

ALTER TABLE pip_releve_ecoute
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_releve_ecoute RENAME COLUMN current_user_fullname TO current_user_full_name;

ALTER TABLE pip_prise_en_compte
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_prise_en_compte RENAME COLUMN current_user_fullname TO current_user_full_name;

ALTER TABLE pip_action_brouillon
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_action_brouillon RENAME COLUMN current_user_fullname TO current_user_full_name;

ALTER TABLE pip_campagne_revue
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_campagne_revue RENAME COLUMN current_user_fullname TO current_user_full_name;

ALTER TABLE pip_instance_circuit
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_instance_circuit RENAME COLUMN current_user_fullname TO current_user_full_name;

ALTER TABLE pip_lien_enjeu
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_lien_enjeu RENAME COLUMN current_user_fullname TO current_user_full_name;

ALTER TABLE pip_lien_ro
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_lien_ro RENAME COLUMN current_user_fullname TO current_user_full_name;

ALTER TABLE pip_synthese_rdp
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_synthese_rdp RENAME COLUMN current_user_fullname TO current_user_full_name;

-- ===== TABLES V2 : renommer updated_at/created_by/updated_by, corriger types, ajouter colonnes manquantes =====

-- pip_configuration
ALTER TABLE pip_configuration RENAME COLUMN updated_at TO update_at;
ALTER TABLE pip_configuration RENAME COLUMN created_by TO created_by_id;
ALTER TABLE pip_configuration RENAME COLUMN updated_by TO update_by_id;
ALTER TABLE pip_configuration
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_configuration
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_critere_pertinence
ALTER TABLE pip_critere_pertinence RENAME COLUMN updated_at TO update_at;
ALTER TABLE pip_critere_pertinence RENAME COLUMN created_by TO created_by_id;
ALTER TABLE pip_critere_pertinence RENAME COLUMN updated_by TO update_by_id;
ALTER TABLE pip_critere_pertinence
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_critere_pertinence
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_partie_interessee
ALTER TABLE pip_partie_interessee RENAME COLUMN updated_at TO update_at;
ALTER TABLE pip_partie_interessee RENAME COLUMN created_by TO created_by_id;
ALTER TABLE pip_partie_interessee RENAME COLUMN updated_by TO update_by_id;
ALTER TABLE pip_partie_interessee
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_partie_interessee
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_evaluation_pertinence
ALTER TABLE pip_evaluation_pertinence RENAME COLUMN updated_at TO update_at;
ALTER TABLE pip_evaluation_pertinence RENAME COLUMN created_by TO created_by_id;
ALTER TABLE pip_evaluation_pertinence RENAME COLUMN updated_by TO update_by_id;
ALTER TABLE pip_evaluation_pertinence
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_evaluation_pertinence
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_note_critere
ALTER TABLE pip_note_critere RENAME COLUMN updated_at TO update_at;
ALTER TABLE pip_note_critere RENAME COLUMN created_by TO created_by_id;
ALTER TABLE pip_note_critere RENAME COLUMN updated_by TO update_by_id;
ALTER TABLE pip_note_critere
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_note_critere
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_exigence
ALTER TABLE pip_exigence RENAME COLUMN updated_at TO update_at;
ALTER TABLE pip_exigence RENAME COLUMN created_by TO created_by_id;
ALTER TABLE pip_exigence RENAME COLUMN updated_by TO update_by_id;
ALTER TABLE pip_exigence
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_exigence
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_plan_prise_en_compte
ALTER TABLE pip_plan_prise_en_compte RENAME COLUMN updated_at TO update_at;
ALTER TABLE pip_plan_prise_en_compte RENAME COLUMN created_by TO created_by_id;
ALTER TABLE pip_plan_prise_en_compte RENAME COLUMN updated_by TO update_by_id;
ALTER TABLE pip_plan_prise_en_compte
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_plan_prise_en_compte
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_campagne_ecoute
ALTER TABLE pip_campagne_ecoute RENAME COLUMN updated_at TO update_at;
ALTER TABLE pip_campagne_ecoute RENAME COLUMN created_by TO created_by_id;
ALTER TABLE pip_campagne_ecoute RENAME COLUMN updated_by TO update_by_id;
ALTER TABLE pip_campagne_ecoute
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_campagne_ecoute
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_interaction
ALTER TABLE pip_interaction RENAME COLUMN updated_at TO update_at;
ALTER TABLE pip_interaction RENAME COLUMN created_by TO created_by_id;
ALTER TABLE pip_interaction RENAME COLUMN updated_by TO update_by_id;
ALTER TABLE pip_interaction
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_interaction
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_evaluation_satisfaction
ALTER TABLE pip_evaluation_satisfaction RENAME COLUMN updated_at TO update_at;
ALTER TABLE pip_evaluation_satisfaction RENAME COLUMN created_by TO created_by_id;
ALTER TABLE pip_evaluation_satisfaction RENAME COLUMN updated_by TO update_by_id;
ALTER TABLE pip_evaluation_satisfaction
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_evaluation_satisfaction
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_revue
ALTER TABLE pip_revue RENAME COLUMN updated_at TO update_at;
ALTER TABLE pip_revue RENAME COLUMN created_by TO created_by_id;
ALTER TABLE pip_revue RENAME COLUMN updated_by TO update_by_id;
ALTER TABLE pip_revue
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_revue
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_conflit
ALTER TABLE pip_conflit RENAME COLUMN updated_at TO update_at;
ALTER TABLE pip_conflit RENAME COLUMN created_by TO created_by_id;
ALTER TABLE pip_conflit RENAME COLUMN updated_by TO update_by_id;
ALTER TABLE pip_conflit
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_conflit
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);
