-- Lot 2 PIP — tables secondaires ISO 9001:2026 §4.2

CREATE TABLE IF NOT EXISTS pip_releve_ecoute (
    id                              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    direction_id                    UUID NOT NULL,
    reference                       VARCHAR(20) NOT NULL UNIQUE,
    partie_interessee_id            UUID NOT NULL,
    partie_interessee_denomination  VARCHAR(200),
    date_releve                     DATE NOT NULL,
    type_interaction                VARCHAR(50) NOT NULL,
    canal                           VARCHAR(50),
    animateur_id                    UUID NOT NULL,
    participants_ids                TEXT,
    participants_noms               TEXT,
    synthese                        VARCHAR(2000) NOT NULL,
    satisfaction_percue             VARCHAR(50),
    signaux                         TEXT,
    suites                          TEXT,
    statut                          VARCHAR(30) NOT NULL DEFAULT 'BROUILLON',
    archive_le                      TIMESTAMP,
    version                         BIGINT NOT NULL DEFAULT 0,
    created_at                      TIMESTAMP NOT NULL DEFAULT now(),
    update_at                       TIMESTAMP,
    created_by_id                   UUID,
    update_by_id                    UUID,
    current_user_fullname           VARCHAR(255),
    current_user_email              VARCHAR(255),
    current_user_structure          VARCHAR(255)
);
CREATE INDEX IF NOT EXISTS idx_releve_ecoute_pi  ON pip_releve_ecoute(direction_id, partie_interessee_id);

CREATE TABLE IF NOT EXISTS pip_prise_en_compte (
    id                          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    direction_id                UUID NOT NULL,
    exigence_id                 UUID NOT NULL,
    exigence_libelle            VARCHAR(300),
    partie_interessee_id        UUID NOT NULL,
    processus_porteur_id        VARCHAR(100),
    processus_porteur_libelle   VARCHAR(200),
    responsable_id              UUID,
    decision_traitement         VARCHAR(50) NOT NULL,
    motif_non_traitement        VARCHAR(50),
    motif_non_traitement_texte  TEXT,
    date_engagement             DATE,
    date_realisation            DATE,
    satisfaction                VARCHAR(50),
    methode_mesure              VARCHAR(300),
    mode_prise_en_compte        VARCHAR(50),
    statut                      VARCHAR(30) NOT NULL DEFAULT 'EN_ATTENTE',
    observations                TEXT,
    version                     BIGINT NOT NULL DEFAULT 0,
    created_at                  TIMESTAMP NOT NULL DEFAULT now(),
    update_at                   TIMESTAMP,
    created_by_id               UUID,
    update_by_id                UUID,
    current_user_fullname       VARCHAR(255),
    current_user_email          VARCHAR(255),
    current_user_structure      VARCHAR(255),
    UNIQUE (direction_id, exigence_id)
);
CREATE INDEX IF NOT EXISTS idx_prise_en_compte_pi ON pip_prise_en_compte(direction_id, partie_interessee_id);

CREATE TABLE IF NOT EXISTS pip_action_brouillon (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    direction_id         UUID NOT NULL,
    reference            VARCHAR(20) NOT NULL,
    partie_interessee_id UUID NOT NULL,
    exigence_id          UUID,
    type_action          VARCHAR(50) NOT NULL,
    libelle              VARCHAR(300) NOT NULL,
    description          TEXT,
    responsable_id       UUID NOT NULL,
    date_echeance        DATE,
    priorite             VARCHAR(20) NOT NULL,
    statut               VARCHAR(30) NOT NULL DEFAULT 'BROUILLON',
    action_externe_id    UUID,
    observations         TEXT,
    version              BIGINT NOT NULL DEFAULT 0,
    created_at           TIMESTAMP NOT NULL DEFAULT now(),
    update_at            TIMESTAMP,
    created_by_id        UUID,
    update_by_id         UUID,
    current_user_fullname  VARCHAR(255),
    current_user_email     VARCHAR(255),
    current_user_structure VARCHAR(255)
);
CREATE INDEX IF NOT EXISTS idx_action_brouillon_pi  ON pip_action_brouillon(direction_id, partie_interessee_id);
CREATE INDEX IF NOT EXISTS idx_action_brouillon_exi ON pip_action_brouillon(direction_id, exigence_id);

CREATE TABLE IF NOT EXISTS pip_campagne_revue (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    direction_id            UUID NOT NULL,
    reference               VARCHAR(20) NOT NULL,
    annee                   INT NOT NULL,
    cycle                   INT NOT NULL,
    date_debut              DATE NOT NULL,
    date_fin                DATE,
    date_cloture_effective  DATE,
    responsable_id          UUID NOT NULL,
    parties_ids             TEXT,
    total_parties           INT NOT NULL DEFAULT 0,
    parties_revues          INT NOT NULL DEFAULT 0,
    statut                  VARCHAR(30) NOT NULL DEFAULT 'EN_PREPARATION',
    observations            TEXT,
    version                 BIGINT NOT NULL DEFAULT 0,
    created_at              TIMESTAMP NOT NULL DEFAULT now(),
    update_at               TIMESTAMP,
    created_by_id           UUID,
    update_by_id            UUID,
    current_user_fullname   VARCHAR(255),
    current_user_email      VARCHAR(255),
    current_user_structure  VARCHAR(255)
);
CREATE INDEX IF NOT EXISTS idx_campagne_revue_annee ON pip_campagne_revue(direction_id, annee, cycle);

CREATE TABLE IF NOT EXISTS pip_instance_circuit (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    direction_id            UUID NOT NULL,
    partie_interessee_id    UUID NOT NULL,
    type_circuit            VARCHAR(50) NOT NULL,
    workflow_instance_id    UUID,
    etape_courante          VARCHAR(10),
    etape_courante_libelle  VARCHAR(100),
    date_ouverture          TIMESTAMP NOT NULL,
    date_cloture            TIMESTAMP,
    statut                  VARCHAR(20) NOT NULL DEFAULT 'OUVERT',
    observations            TEXT,
    version                 BIGINT NOT NULL DEFAULT 0,
    created_at              TIMESTAMP NOT NULL DEFAULT now(),
    update_at               TIMESTAMP,
    created_by_id           UUID,
    update_by_id            UUID,
    current_user_fullname   VARCHAR(255),
    current_user_email      VARCHAR(255),
    current_user_structure  VARCHAR(255)
);
CREATE INDEX IF NOT EXISTS idx_instance_circuit_pi     ON pip_instance_circuit(direction_id, partie_interessee_id);
CREATE INDEX IF NOT EXISTS idx_instance_circuit_statut ON pip_instance_circuit(direction_id, statut);

CREATE TABLE IF NOT EXISTS pip_lien_enjeu (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    direction_id         UUID NOT NULL,
    partie_interessee_id UUID NOT NULL,
    enjeu_id             UUID NOT NULL,
    enjeu_libelle        VARCHAR(200),
    enjeu_categorie      VARCHAR(100),
    nature               VARCHAR(50) NOT NULL,
    impact               TEXT,
    actif                BOOLEAN NOT NULL DEFAULT TRUE,
    created_at           TIMESTAMP NOT NULL DEFAULT now(),
    update_at            TIMESTAMP,
    created_by_id        UUID,
    update_by_id         UUID,
    current_user_fullname  VARCHAR(255),
    current_user_email     VARCHAR(255),
    current_user_structure VARCHAR(255),
    UNIQUE (direction_id, partie_interessee_id, enjeu_id)
);
CREATE INDEX IF NOT EXISTS idx_lien_enjeu_pi    ON pip_lien_enjeu(direction_id, partie_interessee_id);
CREATE INDEX IF NOT EXISTS idx_lien_enjeu_enjeu ON pip_lien_enjeu(direction_id, enjeu_id);

CREATE TABLE IF NOT EXISTS pip_lien_ro (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    direction_id            UUID NOT NULL,
    partie_interessee_id    UUID NOT NULL,
    risque_opportunite_id   UUID NOT NULL,
    type_ro                 VARCHAR(15),
    description_lien        VARCHAR(500),
    actif                   BOOLEAN NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMP NOT NULL DEFAULT now(),
    update_at               TIMESTAMP,
    created_by_id           UUID,
    update_by_id            UUID,
    current_user_fullname   VARCHAR(255),
    current_user_email      VARCHAR(255),
    current_user_structure  VARCHAR(255),
    UNIQUE (direction_id, partie_interessee_id, risque_opportunite_id)
);
CREATE INDEX IF NOT EXISTS idx_lien_ro_pi ON pip_lien_ro(direction_id, partie_interessee_id);
CREATE INDEX IF NOT EXISTS idx_lien_ro_ro ON pip_lien_ro(direction_id, risque_opportunite_id);

CREATE TABLE IF NOT EXISTS pip_synthese_rdp (
    id                        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    direction_id              UUID NOT NULL,
    annee                     INT NOT NULL,
    cycle                     INT NOT NULL,
    date_rdpi                 DATE NOT NULL,
    redacteur_id              UUID,
    total_parties_actives     INT NOT NULL DEFAULT 0,
    total_pertinentes         INT NOT NULL DEFAULT 0,
    total_a_examiner          INT NOT NULL DEFAULT 0,
    total_non_pertinentes     INT NOT NULL DEFAULT 0,
    total_exigences_retenues  INT NOT NULL DEFAULT 0,
    total_exigences_traitees  INT NOT NULL DEFAULT 0,
    exigences_en_retard       INT NOT NULL DEFAULT 0,
    releves_periode           INT NOT NULL DEFAULT 0,
    points_positifs           VARCHAR(2000),
    points_vigilance          VARCHAR(2000),
    decisions                 VARCHAR(2000),
    prochain_revue_objectifs  VARCHAR(1000),
    prochaine_revue_prevue    DATE,
    valide                    BOOLEAN NOT NULL DEFAULT FALSE,
    valide_le                 TIMESTAMP,
    valide_par_id             UUID,
    version                   BIGINT NOT NULL DEFAULT 0,
    created_at                TIMESTAMP NOT NULL DEFAULT now(),
    update_at                 TIMESTAMP,
    created_by_id             UUID,
    update_by_id              UUID,
    current_user_fullname     VARCHAR(255),
    current_user_email        VARCHAR(255),
    current_user_structure    VARCHAR(255),
    UNIQUE (direction_id, annee, cycle)
);
CREATE INDEX IF NOT EXISTS idx_synthese_rdp_direction ON pip_synthese_rdp(direction_id, annee, cycle);
