--
-- contexte-service — V2 : la vie d'un enjeu après sa validation.
--
-- Relevés de surveillance, revues, déclaration sur le changement climatique (ISO 9001 §4.1), et
-- synthèses figées pour la revue de direction (§9.3.2 b).
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

ALTER TABLE public.enj_enjeu
    ADD COLUMN evolution_constatee text,
    ADD COLUMN revue_soumise boolean DEFAULT false NOT NULL,
    ADD COLUMN revue_reportee boolean DEFAULT false NOT NULL,
    -- L'échéance de revue déjà rappelée : un rappel par échéance.
    ADD COLUMN rappel_de_revue date;

-- La boucle où commence le cycle de traitement en cours : une revue qui relance un traitement en ouvre un nouveau.
ALTER TABLE public.enj_plan_traitement ADD COLUMN boucle_initiale integer DEFAULT 0 NOT NULL;

-- ------------------------------------------------------------------ revues

CREATE TABLE public.enj_revue (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    enjeu_id uuid NOT NULL,
    reference character varying(20) NOT NULL,
    type character varying(20) NOT NULL,
    motif_ouverture text NOT NULL,
    date_ouverture date NOT NULL,
    pertinence_avant character varying(15),
    priorite_avant character varying(10),
    evaluation_id uuid,
    evolution text,
    decision character varying(15),
    motif_decision text,
    date_cloture date,
    version bigint DEFAULT 0 NOT NULL,

    CONSTRAINT pk_enj_revue PRIMARY KEY (id),
    CONSTRAINT uk_enj_revue_reference UNIQUE (direction_id, reference),
    CONSTRAINT fk_enj_revue_enjeu FOREIGN KEY (enjeu_id) REFERENCES public.enj_enjeu (id),
    CONSTRAINT ck_enj_revue_type CHECK (type IN ('PERIODIQUE', 'EVENEMENTIELLE', 'REVUE_DIRECTION', 'REACTIVATION')),
    CONSTRAINT ck_enj_revue_decision CHECK (decision IS NULL
        OR decision IN ('MAINTENIR', 'MODIFIER', 'NON_PERTINENT', 'ARCHIVER', 'RELANCER')),
    CONSTRAINT ck_enj_revue_close CHECK (date_cloture IS NULL OR decision IS NOT NULL)
);
-- Un enjeu n'a qu'une revue en cours.
CREATE UNIQUE INDEX uk_enj_revue_en_cours ON public.enj_revue (enjeu_id) WHERE date_cloture IS NULL;
CREATE INDEX idx_enj_revue_direction ON public.enj_revue (direction_id, date_cloture);

ALTER TABLE public.enj_evaluation
    ADD COLUMN revue_id uuid,
    ADD CONSTRAINT fk_enj_evaluation_revue FOREIGN KEY (revue_id) REFERENCES public.enj_revue (id);

-- ------------------------------------------------------------------ relevés de surveillance

CREATE TABLE public.enj_releve (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    enjeu_id uuid NOT NULL,
    date_releve date NOT NULL,
    constat text NOT NULL,
    tendance character varying(15) NOT NULL,
    sources character varying(500),
    changement_significatif boolean DEFAULT false NOT NULL,

    CONSTRAINT pk_enj_releve PRIMARY KEY (id),
    CONSTRAINT fk_enj_releve_enjeu FOREIGN KEY (enjeu_id) REFERENCES public.enj_enjeu (id)
);
CREATE INDEX idx_enj_releve_enjeu ON public.enj_releve (enjeu_id, date_releve DESC);
CREATE INDEX idx_enj_releve_direction ON public.enj_releve (direction_id, date_releve);

-- ------------------------------------------------------------------ changement climatique

CREATE TABLE public.enj_evaluation_climat (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    reference character varying(20) NOT NULL,
    statut character varying(10) NOT NULL,
    -- Nulle tant que rien n'est décidé : le changement climatique n'est jamais pertinent par défaut (RG-ENJ-083).
    decision character varying(15),
    justification text,
    consequences text,
    surveillance text,
    date_reexamen date,
    date_decision date,
    valideur_id character varying(255),
    valideur_nom character varying(255),
    motif_retour text,
    rappel_reexamen date,
    alerte_coherence date,
    version bigint DEFAULT 0 NOT NULL,

    CONSTRAINT pk_enj_evaluation_climat PRIMARY KEY (id),
    CONSTRAINT uk_enj_evaluation_climat_reference UNIQUE (direction_id, reference),
    CONSTRAINT ck_enj_evaluation_climat_statut CHECK (statut IN ('BROUILLON', 'SOUMISE', 'ACTIVE', 'ARCHIVEE')),
    CONSTRAINT ck_enj_evaluation_climat_decision CHECK (decision IS NULL OR decision IN ('PERTINENT', 'NON_PERTINENT')),
    CONSTRAINT ck_enj_evaluation_climat_active CHECK (statut IN ('BROUILLON', 'SOUMISE')
        OR decision IS NOT NULL AND justification IS NOT NULL AND date_reexamen IS NOT NULL)
);
CREATE UNIQUE INDEX uk_enj_climat_active ON public.enj_evaluation_climat (direction_id) WHERE statut = 'ACTIVE';
CREATE UNIQUE INDEX uk_enj_climat_en_cours ON public.enj_evaluation_climat (direction_id) WHERE statut IN ('BROUILLON', 'SOUMISE');

CREATE TABLE public.enj_climat_axe (
    climat_id uuid NOT NULL,
    axe character varying(10) NOT NULL,
    conclusion character varying(15) NOT NULL,
    commentaire text,
    CONSTRAINT pk_enj_climat_axe PRIMARY KEY (climat_id, axe),
    CONSTRAINT fk_enj_climat_axe FOREIGN KEY (climat_id) REFERENCES public.enj_evaluation_climat (id),
    CONSTRAINT ck_enj_climat_axe_conclusion CHECK (conclusion IN ('PERTINENT', 'NON_PERTINENT', 'SANS_OBJET'))
);

CREATE TABLE public.enj_climat_lien (
    climat_id uuid NOT NULL,
    type_cible character varying(15) NOT NULL,
    cible_id uuid NOT NULL,
    libelle character varying(500),
    CONSTRAINT pk_enj_climat_lien PRIMARY KEY (climat_id, type_cible, cible_id),
    CONSTRAINT fk_enj_climat_lien FOREIGN KEY (climat_id) REFERENCES public.enj_evaluation_climat (id),
    CONSTRAINT ck_enj_climat_lien_type CHECK (type_cible IN ('ENJEU', 'PROCESSUS', 'RISQUE', 'OPPORTUNITE'))
);

-- ------------------------------------------------------------------ synthèses de revue de direction

CREATE TABLE public.enj_synthese_rd (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    reference character varying(20) NOT NULL,
    periode_debut date NOT NULL,
    periode_fin date NOT NULL,
    commentaire text,
    -- L'instantané, en JSON : les fichiers PDF et Word en sont le rendu, et ne changent pas plus que lui.
    contenu text NOT NULL,

    CONSTRAINT pk_enj_synthese_rd PRIMARY KEY (id),
    CONSTRAINT uk_enj_synthese_rd_reference UNIQUE (direction_id, reference),
    CONSTRAINT ck_enj_synthese_rd_periode CHECK (periode_debut <= periode_fin)
);

-- Les tableaux de bord et les synthèses relisent le journal d'une direction sur une période.
CREATE INDEX idx_enj_journal_periode ON public.enj_journal (direction_id, created_at);
