-- =============================================================================
-- V6 : Alignement des colonnes d'audit PIP avec AuditEntity
-- AuditEntity utilise : created_by_id varchar, update_by_id varchar,
--   update_at, current_user_full_name, current_user_email, current_user_structure
-- Idempotent : les RENAME COLUMN sont protégés par une fonction helper.
-- =============================================================================

CREATE OR REPLACE FUNCTION _pip_renommer(t text, ancien text, nouveau text) RETURNS void AS $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_schema = current_schema()
                 AND table_name   = t
                 AND column_name  = ancien) THEN
        EXECUTE format('ALTER TABLE %I RENAME COLUMN %I TO %I', t, ancien, nouveau);
    END IF;
END $$ LANGUAGE plpgsql;

-- ===== TABLES V5 : corriger le type (UUID -> varchar) et le nom (fullname -> full_name) =====

ALTER TABLE pip_releve_ecoute
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
SELECT _pip_renommer('pip_releve_ecoute', 'current_user_fullname', 'current_user_full_name');

ALTER TABLE pip_prise_en_compte
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
SELECT _pip_renommer('pip_prise_en_compte', 'current_user_fullname', 'current_user_full_name');

ALTER TABLE pip_action_brouillon
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
SELECT _pip_renommer('pip_action_brouillon', 'current_user_fullname', 'current_user_full_name');

ALTER TABLE pip_campagne_revue
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
SELECT _pip_renommer('pip_campagne_revue', 'current_user_fullname', 'current_user_full_name');

ALTER TABLE pip_instance_circuit
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
SELECT _pip_renommer('pip_instance_circuit', 'current_user_fullname', 'current_user_full_name');

ALTER TABLE pip_lien_enjeu
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
SELECT _pip_renommer('pip_lien_enjeu', 'current_user_fullname', 'current_user_full_name');

ALTER TABLE pip_lien_ro
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
SELECT _pip_renommer('pip_lien_ro', 'current_user_fullname', 'current_user_full_name');

ALTER TABLE pip_synthese_rdp
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
SELECT _pip_renommer('pip_synthese_rdp', 'current_user_fullname', 'current_user_full_name');

-- ===== TABLES V4 : renommer updated_at/created_by/updated_by, corriger types, ajouter colonnes manquantes =====

-- pip_configuration
SELECT _pip_renommer('pip_configuration', 'updated_at',  'update_at');
SELECT _pip_renommer('pip_configuration', 'created_by',  'created_by_id');
SELECT _pip_renommer('pip_configuration', 'updated_by',  'update_by_id');
ALTER TABLE pip_configuration
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_configuration
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_critere_pertinence
SELECT _pip_renommer('pip_critere_pertinence', 'updated_at', 'update_at');
SELECT _pip_renommer('pip_critere_pertinence', 'created_by', 'created_by_id');
SELECT _pip_renommer('pip_critere_pertinence', 'updated_by', 'update_by_id');
ALTER TABLE pip_critere_pertinence
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_critere_pertinence
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_partie_interessee
SELECT _pip_renommer('pip_partie_interessee', 'updated_at', 'update_at');
SELECT _pip_renommer('pip_partie_interessee', 'created_by', 'created_by_id');
SELECT _pip_renommer('pip_partie_interessee', 'updated_by', 'update_by_id');
ALTER TABLE pip_partie_interessee
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_partie_interessee
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_evaluation_pertinence
SELECT _pip_renommer('pip_evaluation_pertinence', 'updated_at', 'update_at');
SELECT _pip_renommer('pip_evaluation_pertinence', 'created_by', 'created_by_id');
SELECT _pip_renommer('pip_evaluation_pertinence', 'updated_by', 'update_by_id');
ALTER TABLE pip_evaluation_pertinence
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_evaluation_pertinence
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_note_critere
SELECT _pip_renommer('pip_note_critere', 'updated_at', 'update_at');
SELECT _pip_renommer('pip_note_critere', 'created_by', 'created_by_id');
SELECT _pip_renommer('pip_note_critere', 'updated_by', 'update_by_id');
ALTER TABLE pip_note_critere
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_note_critere
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_exigence
SELECT _pip_renommer('pip_exigence', 'updated_at', 'update_at');
SELECT _pip_renommer('pip_exigence', 'created_by', 'created_by_id');
SELECT _pip_renommer('pip_exigence', 'updated_by', 'update_by_id');
ALTER TABLE pip_exigence
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_exigence
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_plan_prise_en_compte
SELECT _pip_renommer('pip_plan_prise_en_compte', 'updated_at', 'update_at');
SELECT _pip_renommer('pip_plan_prise_en_compte', 'created_by', 'created_by_id');
SELECT _pip_renommer('pip_plan_prise_en_compte', 'updated_by', 'update_by_id');
ALTER TABLE pip_plan_prise_en_compte
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_plan_prise_en_compte
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_campagne_ecoute
SELECT _pip_renommer('pip_campagne_ecoute', 'updated_at', 'update_at');
SELECT _pip_renommer('pip_campagne_ecoute', 'created_by', 'created_by_id');
SELECT _pip_renommer('pip_campagne_ecoute', 'updated_by', 'update_by_id');
ALTER TABLE pip_campagne_ecoute
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_campagne_ecoute
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_interaction
SELECT _pip_renommer('pip_interaction', 'updated_at', 'update_at');
SELECT _pip_renommer('pip_interaction', 'created_by', 'created_by_id');
SELECT _pip_renommer('pip_interaction', 'updated_by', 'update_by_id');
ALTER TABLE pip_interaction
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_interaction
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_evaluation_satisfaction
SELECT _pip_renommer('pip_evaluation_satisfaction', 'updated_at', 'update_at');
SELECT _pip_renommer('pip_evaluation_satisfaction', 'created_by', 'created_by_id');
SELECT _pip_renommer('pip_evaluation_satisfaction', 'updated_by', 'update_by_id');
ALTER TABLE pip_evaluation_satisfaction
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_evaluation_satisfaction
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_revue
SELECT _pip_renommer('pip_revue', 'updated_at', 'update_at');
SELECT _pip_renommer('pip_revue', 'created_by', 'created_by_id');
SELECT _pip_renommer('pip_revue', 'updated_by', 'update_by_id');
ALTER TABLE pip_revue
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_revue
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

-- pip_conflit
SELECT _pip_renommer('pip_conflit', 'updated_at', 'update_at');
SELECT _pip_renommer('pip_conflit', 'created_by', 'created_by_id');
SELECT _pip_renommer('pip_conflit', 'updated_by', 'update_by_id');
ALTER TABLE pip_conflit
    ALTER COLUMN created_by_id TYPE varchar(255) USING created_by_id::text,
    ALTER COLUMN update_by_id  TYPE varchar(255) USING update_by_id::text;
ALTER TABLE pip_conflit
    ADD COLUMN IF NOT EXISTS current_user_full_name varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_email     varchar(255),
    ADD COLUMN IF NOT EXISTS current_user_structure varchar(255);

DROP FUNCTION _pip_renommer(text, text, text);
