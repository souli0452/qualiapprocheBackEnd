-- =============================================================================
-- V7 : NumerotationPI par direction (C5)
-- Les séries de références deviennent propres à chaque direction au lieu d'être
-- globales.  Nouvelle clé : «BASE|direction_id|année» (ex. «PI|uuid|2026»).
-- Idempotent.
-- =============================================================================

-- 1. La colonne cle était VARCHAR(40) ; une clé avec UUID tient en 46 chars au max.
ALTER TABLE pip_serie_numero ALTER COLUMN cle TYPE VARCHAR(80);

-- 2. Les contraintes UNIQUE sur reference doivent être par direction :
--    deux directions peuvent maintenant générer PI-2026-001 indépendamment.
DO $$
BEGIN
    ALTER TABLE pip_partie_interessee DROP CONSTRAINT IF EXISTS uq_pi_reference;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uq_pi_dir_reference') THEN
        ALTER TABLE pip_partie_interessee
            ADD CONSTRAINT uq_pi_dir_reference UNIQUE (direction_id, reference);
    END IF;

    ALTER TABLE pip_exigence DROP CONSTRAINT IF EXISTS uq_exi_reference;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uq_exi_dir_reference') THEN
        ALTER TABLE pip_exigence
            ADD CONSTRAINT uq_exi_dir_reference UNIQUE (direction_id, reference);
    END IF;

    ALTER TABLE pip_revue DROP CONSTRAINT IF EXISTS uq_revue_reference;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uq_revue_dir_reference') THEN
        ALTER TABLE pip_revue
            ADD CONSTRAINT uq_revue_dir_reference UNIQUE (direction_id, reference);
    END IF;

    ALTER TABLE pip_conflit DROP CONSTRAINT IF EXISTS uq_conf_reference;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uq_conf_dir_reference') THEN
        ALTER TABLE pip_conflit
            ADD CONSTRAINT uq_conf_dir_reference UNIQUE (direction_id, reference);
    END IF;

    -- V5 créait la contrainte inline sur pip_releve_ecoute (nom auto PostgreSQL)
    ALTER TABLE pip_releve_ecoute DROP CONSTRAINT IF EXISTS pip_releve_ecoute_reference_key;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uq_rel_dir_reference') THEN
        ALTER TABLE pip_releve_ecoute
            ADD CONSTRAINT uq_rel_dir_reference UNIQUE (direction_id, reference);
    END IF;
END$$;

-- 3. Amorcer les séries par direction depuis les références existantes.
--    ON CONFLICT … DO UPDATE garantit l'idempotence.

-- PI-YYYY-NNN → année = partie 2, numéro = partie 3
INSERT INTO pip_serie_numero (cle, valeur, version)
SELECT 'PI|' || pi.direction_id::text || '|' || SPLIT_PART(pi.reference, '-', 2),
       MAX(CAST(SPLIT_PART(pi.reference, '-', 3) AS BIGINT)),
       0
FROM pip_partie_interessee pi
WHERE pi.reference ~ '^PI-[0-9]{4}-[0-9]+$'
GROUP BY pi.direction_id, SPLIT_PART(pi.reference, '-', 2)
ON CONFLICT (cle) DO UPDATE
    SET valeur = GREATEST(EXCLUDED.valeur, pip_serie_numero.valeur);

-- EXI-YYYY-NNN
INSERT INTO pip_serie_numero (cle, valeur, version)
SELECT 'EXI|' || e.direction_id::text || '|' || SPLIT_PART(e.reference, '-', 2),
       MAX(CAST(SPLIT_PART(e.reference, '-', 3) AS BIGINT)),
       0
FROM pip_exigence e
WHERE e.reference ~ '^EXI-[0-9]{4}-[0-9]+$'
GROUP BY e.direction_id, SPLIT_PART(e.reference, '-', 2)
ON CONFLICT (cle) DO UPDATE
    SET valeur = GREATEST(EXCLUDED.valeur, pip_serie_numero.valeur);

-- REV-PI-YYYY-NNN → année = partie 3, numéro = partie 4
INSERT INTO pip_serie_numero (cle, valeur, version)
SELECT 'REV|' || r.direction_id::text || '|' || SPLIT_PART(r.reference, '-', 3),
       MAX(CAST(SPLIT_PART(r.reference, '-', 4) AS BIGINT)),
       0
FROM pip_revue r
WHERE r.reference ~ '^REV-PI-[0-9]{4}-[0-9]+$'
GROUP BY r.direction_id, SPLIT_PART(r.reference, '-', 3)
ON CONFLICT (cle) DO UPDATE
    SET valeur = GREATEST(EXCLUDED.valeur, pip_serie_numero.valeur);

-- CONF-YYYY-NNN
INSERT INTO pip_serie_numero (cle, valeur, version)
SELECT 'CONF|' || c.direction_id::text || '|' || SPLIT_PART(c.reference, '-', 2),
       MAX(CAST(SPLIT_PART(c.reference, '-', 3) AS BIGINT)),
       0
FROM pip_conflit c
WHERE c.reference ~ '^CONF-[0-9]{4}-[0-9]+$'
GROUP BY c.direction_id, SPLIT_PART(c.reference, '-', 2)
ON CONFLICT (cle) DO UPDATE
    SET valeur = GREATEST(EXCLUDED.valeur, pip_serie_numero.valeur);

-- REL-PI-YYYY-NNN
INSERT INTO pip_serie_numero (cle, valeur, version)
SELECT 'REL|' || re.direction_id::text || '|' || SPLIT_PART(re.reference, '-', 3),
       MAX(CAST(SPLIT_PART(re.reference, '-', 4) AS BIGINT)),
       0
FROM pip_releve_ecoute re
WHERE re.reference ~ '^REL-PI-[0-9]{4}-[0-9]+$'
GROUP BY re.direction_id, SPLIT_PART(re.reference, '-', 3)
ON CONFLICT (cle) DO UPDATE
    SET valeur = GREATEST(EXCLUDED.valeur, pip_serie_numero.valeur);

-- CAMP-PI-YYYY-NNN
INSERT INTO pip_serie_numero (cle, valeur, version)
SELECT 'CAMP|' || cr.direction_id::text || '|' || SPLIT_PART(cr.reference, '-', 3),
       MAX(CAST(SPLIT_PART(cr.reference, '-', 4) AS BIGINT)),
       0
FROM pip_campagne_revue cr
WHERE cr.reference ~ '^CAMP-PI-[0-9]{4}-[0-9]+$'
GROUP BY cr.direction_id, SPLIT_PART(cr.reference, '-', 3)
ON CONFLICT (cle) DO UPDATE
    SET valeur = GREATEST(EXCLUDED.valeur, pip_serie_numero.valeur);

-- ACT-PI-YYYY-NNN
INSERT INTO pip_serie_numero (cle, valeur, version)
SELECT 'ACT|' || ab.direction_id::text || '|' || SPLIT_PART(ab.reference, '-', 3),
       MAX(CAST(SPLIT_PART(ab.reference, '-', 4) AS BIGINT)),
       0
FROM pip_action_brouillon ab
WHERE ab.reference ~ '^ACT-PI-[0-9]{4}-[0-9]+$'
GROUP BY ab.direction_id, SPLIT_PART(ab.reference, '-', 3)
ON CONFLICT (cle) DO UPDATE
    SET valeur = GREATEST(EXCLUDED.valeur, pip_serie_numero.valeur);
