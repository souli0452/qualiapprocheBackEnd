--
-- planification-service — V12 : le registre des risques (module Risques et opportunités, phase 1).
--
-- Le module est hébergé ici, à côté du pilotage : il en reprend le journal, la numérotation et la
-- lecture des processus. Les autres modules n'y sont que des identifiants et des libellés
-- recopiés, sans clé étrangère (processus du référentiel, utilisateurs Keycloak).
--
-- Le statut métier est porté par la fiche ; le cycle de vie sera conduit par le moteur de circuits
-- (phase suivante). Les cotations ne s'effacent pas : leur suite est l'historique du risque.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

-- Réglages du module, un par direction : échelle, seuils de niveau, appétence, délais.
CREATE TABLE public.reglages_risques (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    echelle integer NOT NULL,
    seuil_modere integer NOT NULL,
    seuil_eleve integer NOT NULL,
    seuil_critique integer NOT NULL,
    seuil_appetence integer NOT NULL,
    arbitrage_direction boolean NOT NULL,
    delai_traitement_critique_jours integer NOT NULL,
    delai_traitement_eleve_jours integer NOT NULL,
    delai_traitement_modere_jours integer NOT NULL,
    revue_critique_mois integer NOT NULL,
    revue_eleve_mois integer NOT NULL,
    revue_modere_mois integer NOT NULL,
    revue_faible_mois integer NOT NULL,
    version bigint DEFAULT 0 NOT NULL,

    CONSTRAINT pk_reglages_risques PRIMARY KEY (id),
    CONSTRAINT uk_reglages_risques_direction UNIQUE (direction_id),
    CONSTRAINT ck_reglages_risques_echelle CHECK (echelle BETWEEN 3 AND 10),
    CONSTRAINT ck_reglages_risques_seuils CHECK (1 < seuil_modere AND seuil_modere < seuil_eleve
        AND seuil_eleve < seuil_critique AND seuil_critique <= echelle * echelle),
    CONSTRAINT ck_reglages_risques_appetence CHECK (seuil_appetence BETWEEN 1 AND echelle * echelle)
);

-- Fiche risque.
CREATE TABLE public.risque (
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
    intitule character varying(255) NOT NULL,
    evenement_redoute text,
    processus_id uuid NOT NULL,
    processus_libelle character varying(255),
    categorie character varying(100),
    source character varying(30),
    responsable_id character varying(255),
    responsable_nom character varying(255),
    pilote_id character varying(255),
    pilote_nom character varying(255),
    activite character varying(255),
    perimetre character varying(255),
    objectifs_impactes text,
    statut character varying(30) NOT NULL,
    option_traitement character varying(20),
    justification_traitement text,
    archive boolean DEFAULT false NOT NULL,
    score_brut integer,
    score_actuel integer,
    score_cible integer,
    version bigint DEFAULT 0 NOT NULL,

    CONSTRAINT pk_risque PRIMARY KEY (id),
    CONSTRAINT uk_risque_reference UNIQUE (direction_id, reference),
    CONSTRAINT ck_risque_statut CHECK (statut IN ('BROUILLON', 'EN_ANALYSE', 'A_VALIDER', 'EN_TRAITEMENT',
        'EN_SUIVI', 'A_REEVALUER', 'A_CLOTURER', 'SOUS_SURVEILLANCE', 'CLOS', 'REJETE')),
    CONSTRAINT ck_risque_source CHECK (source IS NULL OR source IN ('ATELIER', 'AUDIT', 'NON_CONFORMITE',
        'RECLAMATION', 'REVUE_DIRECTION', 'VEILLE', 'ENJEU', 'PARTIE_INTERESSEE', 'CHECK_LIST', 'INCIDENT', 'AUTRE')),
    CONSTRAINT ck_risque_option CHECK (option_traitement IS NULL
        OR option_traitement IN ('EVITER', 'REDUIRE', 'PARTAGER', 'ACCEPTER'))
);

CREATE INDEX idx_risque_direction ON public.risque (direction_id, reference);
CREATE INDEX idx_risque_processus ON public.risque (processus_id);

-- Causes et conséquences d'un risque, dans l'ordre de saisie.
CREATE TABLE public.risque_cause (
    risque_id uuid NOT NULL,
    ordre integer NOT NULL,
    libelle character varying(500) NOT NULL,
    CONSTRAINT pk_risque_cause PRIMARY KEY (risque_id, ordre),
    CONSTRAINT fk_risque_cause_risque FOREIGN KEY (risque_id) REFERENCES public.risque (id)
);

CREATE TABLE public.risque_consequence (
    risque_id uuid NOT NULL,
    ordre integer NOT NULL,
    libelle character varying(500) NOT NULL,
    CONSTRAINT pk_risque_consequence PRIMARY KEY (risque_id, ordre),
    CONSTRAINT fk_risque_consequence_risque FOREIGN KEY (risque_id) REFERENCES public.risque (id)
);

-- Historique des cotations : brute, actuelle, cible.
CREATE TABLE public.cotation_risque (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    risque_id uuid NOT NULL,
    type character varying(10) NOT NULL,
    probabilite integer NOT NULL,
    gravite integer NOT NULL,
    score integer NOT NULL,
    niveau character varying(10) NOT NULL,
    commentaire text,

    CONSTRAINT pk_cotation_risque PRIMARY KEY (id),
    CONSTRAINT fk_cotation_risque_risque FOREIGN KEY (risque_id) REFERENCES public.risque (id),
    CONSTRAINT ck_cotation_risque_type CHECK (type IN ('BRUTE', 'ACTUELLE', 'CIBLE')),
    CONSTRAINT ck_cotation_risque_niveau CHECK (niveau IN ('FAIBLE', 'MODERE', 'ELEVE', 'CRITIQUE')),
    CONSTRAINT ck_cotation_risque_axes CHECK (probabilite >= 1 AND gravite >= 1 AND score = probabilite * gravite)
);

CREATE INDEX idx_cotation_risque ON public.cotation_risque (risque_id, created_at DESC);

-- Ce que le circuit des risques ajoute à la fiche : la prochaine revue d'un risque sous
-- surveillance, et les faits déjà déclarés au moteur (pour n'envoyer que ceux qui changent).
ALTER TABLE public.risque ADD COLUMN date_prochaine_revue date;
ALTER TABLE public.risque ADD COLUMN faits character varying(500);

-- L'avancement des plans d'action du risque, publié par amelioration-service : il ouvre la fin
-- du traitement quand toutes les actions sont soldées. L'instant du relevé écarte un relevé attardé.
ALTER TABLE public.risque ADD COLUMN plans_total integer NOT NULL DEFAULT 0;
ALTER TABLE public.risque ADD COLUMN plans_soldes integer NOT NULL DEFAULT 0;
ALTER TABLE public.risque ADD COLUMN plans_releves_le timestamp with time zone;
