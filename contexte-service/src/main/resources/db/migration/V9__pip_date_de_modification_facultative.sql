-- La date de modification n'est posée qu'à la première modification (AuditEntity) : obligatoire, elle
-- faisait refuser toute création dans ces dix tables. Le reste du service la laisse facultative ; la
-- valeur par défaut part aussi, une fiche neuve n'ayant pas été modifiée. Idempotent.
ALTER TABLE pip_partie_interessee
    ALTER COLUMN update_at DROP NOT NULL,
    ALTER COLUMN update_at DROP DEFAULT;
ALTER TABLE pip_exigence
    ALTER COLUMN update_at DROP NOT NULL,
    ALTER COLUMN update_at DROP DEFAULT;
ALTER TABLE pip_evaluation_pertinence
    ALTER COLUMN update_at DROP NOT NULL,
    ALTER COLUMN update_at DROP DEFAULT;
ALTER TABLE pip_note_critere
    ALTER COLUMN update_at DROP NOT NULL,
    ALTER COLUMN update_at DROP DEFAULT;
ALTER TABLE pip_critere_pertinence
    ALTER COLUMN update_at DROP NOT NULL,
    ALTER COLUMN update_at DROP DEFAULT;
ALTER TABLE pip_configuration
    ALTER COLUMN update_at DROP NOT NULL,
    ALTER COLUMN update_at DROP DEFAULT;
ALTER TABLE pip_revue
    ALTER COLUMN update_at DROP NOT NULL,
    ALTER COLUMN update_at DROP DEFAULT;
ALTER TABLE pip_conflit
    ALTER COLUMN update_at DROP NOT NULL,
    ALTER COLUMN update_at DROP DEFAULT;
ALTER TABLE pip_plan_prise_en_compte
    ALTER COLUMN update_at DROP NOT NULL,
    ALTER COLUMN update_at DROP DEFAULT;
ALTER TABLE pip_campagne_ecoute
    ALTER COLUMN update_at DROP NOT NULL,
    ALTER COLUMN update_at DROP DEFAULT;
