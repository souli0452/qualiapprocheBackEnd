-- =============================================================================
-- V4 : Schéma initial du module PIP (Parties Intéressées Pertinentes)
-- ISO 9001:2026 §4.2 — contexte-service
-- =============================================================================

-- Numérotation des séries (sans directionId — clé métier unique)
CREATE TABLE pip_serie_numero (
    cle     VARCHAR(40) NOT NULL,
    valeur  BIGINT      NOT NULL DEFAULT 0,
    version BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT pk_pip_serie_numero PRIMARY KEY (cle)
);

-- Configuration PIP par direction
CREATE TABLE pip_configuration (
    id                        UUID        NOT NULL,
    direction_id              UUID        NOT NULL,
    seuil_pertinente          INTEGER     NOT NULL DEFAULT 60,
    seuil_a_reexaminer        INTEGER     NOT NULL DEFAULT 40,
    freq_haute_mois           INTEGER     NOT NULL DEFAULT 6,
    freq_standard_mois        INTEGER     NOT NULL DEFAULT 12,
    freq_non_pertinente_mois  INTEGER     NOT NULL DEFAULT 24,
    delai_relance_jours       INTEGER     NOT NULL DEFAULT 30,
    responsable_pip_id        UUID,
    responsable_pip_nom       VARCHAR(200),
    activations_conflit       BOOLEAN     NOT NULL DEFAULT FALSE,
    seuil_budget              BIGINT,
    observations              TEXT,
    version                   BIGINT      NOT NULL DEFAULT 0,
    created_at                TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at                TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_by                UUID,
    updated_by                UUID,
    CONSTRAINT pk_pip_configuration PRIMARY KEY (id)
);
CREATE UNIQUE INDEX idx_pipconf_direction ON pip_configuration (direction_id);

-- Critères de pertinence par direction
CREATE TABLE pip_critere_pertinence (
    id           UUID         NOT NULL,
    direction_id UUID         NOT NULL,
    code         VARCHAR(10)  NOT NULL,
    libelle      VARCHAR(200) NOT NULL,
    aide         TEXT,
    poids        INTEGER      NOT NULL,
    determinant  BOOLEAN      NOT NULL DEFAULT FALSE,
    actif        BOOLEAN      NOT NULL DEFAULT TRUE,
    ordre        INTEGER      NOT NULL DEFAULT 0,
    version      BIGINT       NOT NULL DEFAULT 0,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_by   UUID,
    updated_by   UUID,
    CONSTRAINT pk_pip_critere_pertinence PRIMARY KEY (id),
    CONSTRAINT uq_cp_code_direction UNIQUE (code, direction_id)
);
CREATE INDEX idx_cp_direction ON pip_critere_pertinence (direction_id);

-- Parties intéressées
CREATE TABLE pip_partie_interessee (
    id                            UUID         NOT NULL,
    direction_id                  UUID         NOT NULL,
    reference                     VARCHAR(20)  NOT NULL,
    denomination                  VARCHAR(200) NOT NULL,
    acronyme                      VARCHAR(20),
    nature                        VARCHAR(30)  NOT NULL,
    categorie_id                  UUID,
    description                   TEXT,
    segments                      TEXT,
    secteur_activite              VARCHAR(100),
    pays                          VARCHAR(80),
    site_web                      VARCHAR(255),
    coordonnees                   VARCHAR(500),
    interlocuteur                 VARCHAR(200),
    fournisseur_ref_id            UUID,
    fournisseur_lib               VARCHAR(200),
    responsable_id                UUID,
    responsable_surveillance_id   UUID,
    pouvoir                       INTEGER,
    interet                       INTEGER,
    attitude                      VARCHAR(20),
    strategie_relation            VARCHAR(30),
    motif_strategie               TEXT,
    canaux                        TEXT,
    frequence_echange             VARCHAR(20),
    methode_evaluation            VARCHAR(30),
    score                         NUMERIC(5,2),
    resultat_propose              VARCHAR(20),
    pertinence                    VARCHAR(20),
    justification                 TEXT,
    priorite                      VARCHAR(10),
    confidentiel                  BOOLEAN      NOT NULL DEFAULT FALSE,
    statut                        VARCHAR(20)  NOT NULL,
    date_prochaine_revue          DATE,
    derniere_revue                DATE,
    archive                       BOOLEAN      NOT NULL DEFAULT FALSE,
    motif_archivage               VARCHAR(500),
    motif_rejet                   VARCHAR(500),
    observations                  TEXT,
    version                       BIGINT       NOT NULL DEFAULT 0,
    created_at                    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at                    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_by                    UUID,
    updated_by                    UUID,
    CONSTRAINT pk_pip_partie_interessee PRIMARY KEY (id),
    CONSTRAINT uq_pi_reference UNIQUE (reference)
);
CREATE INDEX idx_pi_direction ON pip_partie_interessee (direction_id);
CREATE INDEX idx_pi_statut    ON pip_partie_interessee (statut);

-- Évaluations de pertinence (immuables)
CREATE TABLE pip_evaluation_pertinence (
    id                            UUID    NOT NULL,
    direction_id                  UUID    NOT NULL,
    partie_interessee_id          UUID    NOT NULL,
    partie_interessee_denomination VARCHAR(200) NOT NULL,
    date_evaluation               DATE    NOT NULL,
    score                         INTEGER NOT NULL,
    pertinente_de_droit           BOOLEAN NOT NULL DEFAULT FALSE,
    note_influence                INTEGER NOT NULL,
    note_interet                  INTEGER NOT NULL,
    observations                  TEXT,
    created_at                    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at                    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_by                    UUID,
    updated_by                    UUID,
    CONSTRAINT pk_pip_evaluation_pertinence PRIMARY KEY (id)
);
CREATE INDEX idx_ep_pi        ON pip_evaluation_pertinence (partie_interessee_id);
CREATE INDEX idx_ep_direction  ON pip_evaluation_pertinence (direction_id);

-- Notes par critère (rattachées à une évaluation)
CREATE TABLE pip_note_critere (
    id                        UUID         NOT NULL,
    direction_id              UUID         NOT NULL,
    evaluation_pertinence_id  UUID         NOT NULL,
    critere_id                UUID         NOT NULL,
    critere_code              VARCHAR(10)  NOT NULL,
    critere_libelle           VARCHAR(200) NOT NULL,
    poids                     INTEGER      NOT NULL,
    note                      INTEGER      NOT NULL,
    commentaire               VARCHAR(500),
    created_at                TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at                TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_by                UUID,
    updated_by                UUID,
    CONSTRAINT pk_pip_note_critere PRIMARY KEY (id)
);
CREATE INDEX idx_nc_eval      ON pip_note_critere (evaluation_pertinence_id);
CREATE INDEX idx_nc_direction  ON pip_note_critere (direction_id);

-- Exigences des parties intéressées
CREATE TABLE pip_exigence (
    id                              UUID         NOT NULL,
    direction_id                    UUID         NOT NULL,
    reference                       VARCHAR(20)  NOT NULL,
    partie_interessee_id            UUID         NOT NULL,
    partie_interessee_denomination  VARCHAR(200) NOT NULL,
    libelle                         VARCHAR(300) NOT NULL,
    description                     TEXT,
    type_exigence                   VARCHAR(20)  NOT NULL,
    domaine                         VARCHAR(25),
    source                          VARCHAR(25),
    reference_texte                 VARCHAR(300),
    date_application                DATE,
    lie_climat                      BOOLEAN      NOT NULL DEFAULT FALSE,
    pertinente                      BOOLEAN      NOT NULL DEFAULT TRUE,
    motif_non_pertinence            VARCHAR(500),
    decision_traitement             VARCHAR(15),
    motif_non_traitement            TEXT,
    processus_porteur_id            UUID,
    responsable_exigence_id         UUID,
    mode_prise_en_compte            VARCHAR(15),
    satisfaction                    VARCHAR(20),
    methode_mesure                  VARCHAR(300),
    priorite                        VARCHAR(10),
    statut                          VARCHAR(20)  NOT NULL,
    date_echeance                   DATE,
    arbitrage_direction_requis      BOOLEAN      NOT NULL DEFAULT FALSE,
    motif_obsolescence              VARCHAR(500),
    observations                    TEXT,
    version                         BIGINT       NOT NULL DEFAULT 0,
    created_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at                      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_by                      UUID,
    updated_by                      UUID,
    CONSTRAINT pk_pip_exigence PRIMARY KEY (id),
    CONSTRAINT uq_exi_reference UNIQUE (reference)
);
CREATE INDEX idx_exi_direction ON pip_exigence (direction_id);
CREATE INDEX idx_exi_pi        ON pip_exigence (partie_interessee_id);
CREATE INDEX idx_exi_statut    ON pip_exigence (statut);

-- Plans de prise en compte des exigences
CREATE TABLE pip_plan_prise_en_compte (
    id                            UUID         NOT NULL,
    direction_id                  UUID         NOT NULL,
    exigence_id                   UUID         NOT NULL,
    exigence_reference            VARCHAR(20)  NOT NULL,
    partie_interessee_id          UUID         NOT NULL,
    partie_interessee_denomination VARCHAR(200) NOT NULL,
    action                        VARCHAR(300) NOT NULL,
    detail                        TEXT,
    responsable_id                UUID,
    responsable_nom               VARCHAR(200),
    date_echeance                 DATE         NOT NULL,
    date_realisation              DATE,
    realise                       BOOLEAN      NOT NULL DEFAULT FALSE,
    observations                  TEXT,
    version                       BIGINT       NOT NULL DEFAULT 0,
    created_at                    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at                    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_by                    UUID,
    updated_by                    UUID,
    CONSTRAINT pk_pip_plan_prise_en_compte PRIMARY KEY (id)
);
CREATE INDEX idx_plan_direction ON pip_plan_prise_en_compte (direction_id);
CREATE INDEX idx_plan_exigence  ON pip_plan_prise_en_compte (exigence_id);
CREATE INDEX idx_plan_pi        ON pip_plan_prise_en_compte (partie_interessee_id);

-- Campagnes d'écoute
CREATE TABLE pip_campagne_ecoute (
    id               UUID         NOT NULL,
    direction_id     UUID         NOT NULL,
    libelle          VARCHAR(200) NOT NULL,
    objectif         TEXT,
    type_interaction VARCHAR(30),
    canal            VARCHAR(20),
    date_debut       DATE         NOT NULL,
    date_fin         DATE,
    cloturee         BOOLEAN      NOT NULL DEFAULT FALSE,
    bilan            TEXT,
    version          BIGINT       NOT NULL DEFAULT 0,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_by       UUID,
    updated_by       UUID,
    CONSTRAINT pk_pip_campagne_ecoute PRIMARY KEY (id)
);
CREATE INDEX idx_ce_direction ON pip_campagne_ecoute (direction_id);

-- Interactions (écoute des PI)
CREATE TABLE pip_interaction (
    id                            UUID         NOT NULL,
    direction_id                  UUID         NOT NULL,
    partie_interessee_id          UUID         NOT NULL,
    partie_interessee_denomination VARCHAR(200) NOT NULL,
    campagne_id                   UUID,
    type_interaction              VARCHAR(30)  NOT NULL,
    date_interaction              DATE         NOT NULL,
    objet                         VARCHAR(300) NOT NULL,
    compte_rendu                  TEXT,
    est_relance                   BOOLEAN      NOT NULL DEFAULT FALSE,
    observations                  TEXT,
    created_at                    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at                    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_by                    UUID,
    updated_by                    UUID,
    CONSTRAINT pk_pip_interaction PRIMARY KEY (id)
);
CREATE INDEX idx_int_direction ON pip_interaction (direction_id);
CREATE INDEX idx_int_pi        ON pip_interaction (partie_interessee_id);
CREATE INDEX idx_int_campagne  ON pip_interaction (campagne_id);

-- Évaluations de satisfaction (immuables)
CREATE TABLE pip_evaluation_satisfaction (
    id                            UUID         NOT NULL,
    direction_id                  UUID         NOT NULL,
    partie_interessee_id          UUID         NOT NULL,
    partie_interessee_denomination VARCHAR(200) NOT NULL,
    revue_id                      UUID,
    date_evaluation               DATE         NOT NULL,
    niveau_satisfaction           VARCHAR(20)  NOT NULL,
    points_positifs               TEXT,
    points_amelioration           TEXT,
    attentes_non_couvertes        TEXT,
    observations                  TEXT,
    created_at                    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at                    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_by                    UUID,
    updated_by                    UUID,
    CONSTRAINT pk_pip_evaluation_satisfaction PRIMARY KEY (id)
);
CREATE INDEX idx_es_pi        ON pip_evaluation_satisfaction (partie_interessee_id);
CREATE INDEX idx_es_revue      ON pip_evaluation_satisfaction (revue_id);
CREATE INDEX idx_es_direction  ON pip_evaluation_satisfaction (direction_id);

-- Revues des parties intéressées
CREATE TABLE pip_revue (
    id                            UUID         NOT NULL,
    direction_id                  UUID         NOT NULL,
    reference                     VARCHAR(20)  NOT NULL,
    partie_interessee_id          UUID         NOT NULL,
    partie_interessee_denomination VARCHAR(200) NOT NULL,
    date_revue                    DATE         NOT NULL,
    date_prochaine_revue          DATE,
    objet                         VARCHAR(300),
    contexte                      TEXT,
    declencheur                   VARCHAR(30),
    score_precedent               NUMERIC(5,2),
    pertinence_precedente         VARCHAR(20),
    conclusions                   TEXT,
    decision                      VARCHAR(20),
    score_nouveau                 NUMERIC(5,2),
    pertinence_nouvelle           VARCHAR(20),
    cloturee                      BOOLEAN      NOT NULL DEFAULT FALSE,
    date_cloture                  DATE,
    version                       BIGINT       NOT NULL DEFAULT 0,
    created_at                    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at                    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_by                    UUID,
    updated_by                    UUID,
    CONSTRAINT pk_pip_revue PRIMARY KEY (id),
    CONSTRAINT uq_revue_reference UNIQUE (reference)
);
CREATE INDEX idx_revue_direction ON pip_revue (direction_id);
CREATE INDEX idx_revue_pi        ON pip_revue (partie_interessee_id);

-- Conflits entre parties intéressées
CREATE TABLE pip_conflit (
    id                            UUID         NOT NULL,
    direction_id                  UUID         NOT NULL,
    reference                     VARCHAR(20)  NOT NULL,
    partie_interessee_id          UUID         NOT NULL,
    partie_interessee_denomination VARCHAR(200) NOT NULL,
    objet                         VARCHAR(300) NOT NULL,
    description                   TEXT,
    date_signalement              DATE         NOT NULL,
    arbitrage_direction_requis    BOOLEAN      NOT NULL DEFAULT FALSE,
    decision_arbitrage            TEXT,
    arbitre_id                    UUID,
    arbitre_nom                   VARCHAR(200),
    date_arbitrage                DATE,
    cloture                       BOOLEAN      NOT NULL DEFAULT FALSE,
    date_cloture                  DATE,
    observations                  TEXT,
    version                       BIGINT       NOT NULL DEFAULT 0,
    created_at                    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at                    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_by                    UUID,
    updated_by                    UUID,
    CONSTRAINT pk_pip_conflit PRIMARY KEY (id),
    CONSTRAINT uq_conf_reference UNIQUE (reference)
);
CREATE INDEX idx_conf_direction ON pip_conflit (direction_id);
CREATE INDEX idx_conf_pi        ON pip_conflit (partie_interessee_id);

-- Boîte d'envoi de courriels (patron transactional outbox)
CREATE TABLE pip_message_sortant (
    id                      UUID         NOT NULL,
    destination             VARCHAR(200) NOT NULL,
    type                    VARCHAR(64)  NOT NULL,
    contenu                 TEXT         NOT NULL,
    statut                  VARCHAR(16)  NOT NULL,
    tentatives              INTEGER      NOT NULL DEFAULT 0,
    prochaine_tentative_at  TIMESTAMP    NOT NULL,
    derniere_erreur         TEXT,
    cree_le                 TIMESTAMP    NOT NULL,
    publie_le               TIMESTAMP,
    CONSTRAINT pk_pip_message_sortant PRIMARY KEY (id)
);
CREATE INDEX idx_pip_msg_statut ON pip_message_sortant (statut, prochaine_tentative_at);

-- Données initiales : séries de numérotation par direction (lignes insérées à la demande dans le service)
-- Les séries seront créées automatiquement par NumerotationPI au premier appel.
