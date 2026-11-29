--
-- planification-service — V2 : objectifs, indicateurs et périodes de mesure (M15, phase 1).
--
-- Le processus porteur est une structure du référentiel (structure_id) : un UUID sans clé
-- étrangère, la structure vivant dans une autre base. Les responsables sont des utilisateurs
-- Keycloak, gardés par leur identifiant.
--
-- Rien ne s'efface : un objectif ou un indicateur se désactive (actif), et l'historique reste.
-- Toute création ou modification sensible laisse une ligne au journal (journal_pilotage), qui
-- ne se modifie ni ne s'efface.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

-- Séries de numérotation du service : OBJ-<SIGLE>-nn et IND-<SIGLE>-nn (common, AttributionDeNumero).
CREATE TABLE public.serie_numero (
    cle_serie       varchar(128) NOT NULL,
    valeur_courante bigint       NOT NULL,
    CONSTRAINT serie_numero_pkey PRIMARY KEY (cle_serie),
    CONSTRAINT ck_serie_numero_positive CHECK (valeur_courante >= 0)
);

-- Objectif d'un processus pour un exercice ; peut décliner un objectif parent.
CREATE TABLE public.objectif (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    code character varying(30) NOT NULL,
    intitule character varying(255) NOT NULL,
    description text,
    structure_id uuid NOT NULL,
    exercice_id uuid NOT NULL,
    type_objectif_id uuid NOT NULL,
    objectif_parent_id uuid,
    responsable_id character varying(255) NOT NULL,
    date_debut date NOT NULL,
    date_fin date NOT NULL,
    actif boolean DEFAULT true NOT NULL,

    CONSTRAINT pk_objectif PRIMARY KEY (id),
    CONSTRAINT uk_objectif_code UNIQUE (direction_id, code),
    CONSTRAINT fk_objectif_exercice FOREIGN KEY (exercice_id) REFERENCES public.exercice (id),
    CONSTRAINT fk_objectif_type FOREIGN KEY (type_objectif_id) REFERENCES public.type_objectif (id),
    CONSTRAINT fk_objectif_parent FOREIGN KEY (objectif_parent_id) REFERENCES public.objectif (id),
    CONSTRAINT ck_objectif_dates CHECK (date_debut <= date_fin)
);

CREATE INDEX idx_objectif_processus ON public.objectif (structure_id, exercice_id);
CREATE INDEX idx_objectif_direction ON public.objectif (direction_id);

-- Indicateur de performance rattaché à un objectif. Le processus y est recopié pour les lectures
-- par processus (tableau de bord, alertes).
CREATE TABLE public.indicateur (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    code character varying(30) NOT NULL,
    intitule character varying(255) NOT NULL,
    definition text NOT NULL,
    mode_calcul text NOT NULL,
    source_donnees character varying(255),
    objectif_id uuid NOT NULL,
    structure_id uuid NOT NULL,
    unite_mesure_id uuid NOT NULL,
    sens character varying(10) NOT NULL,
    frequence character varying(15) NOT NULL,
    poids integer NOT NULL,
    origine character varying(15) NOT NULL,
    cible numeric(12,4) NOT NULL,
    seuil_critique numeric(12,4) NOT NULL,
    delai_saisie_jours integer,
    preuve_obligatoire boolean DEFAULT false NOT NULL,
    responsable_mesure_id character varying(255) NOT NULL,
    actif boolean DEFAULT true NOT NULL,
    date_activation date NOT NULL,
    date_desactivation date,
    motif_desactivation text,

    CONSTRAINT pk_indicateur PRIMARY KEY (id),
    CONSTRAINT uk_indicateur_code UNIQUE (direction_id, code),
    CONSTRAINT fk_indicateur_objectif FOREIGN KEY (objectif_id) REFERENCES public.objectif (id),
    CONSTRAINT fk_indicateur_unite FOREIGN KEY (unite_mesure_id) REFERENCES public.unite_mesure (id),
    CONSTRAINT ck_indicateur_sens CHECK (sens IN ('MAXIMISER', 'MINIMISER')),
    CONSTRAINT ck_indicateur_frequence CHECK (frequence IN ('MENSUELLE', 'TRIMESTRIELLE', 'SEMESTRIELLE', 'ANNUELLE')),
    CONSTRAINT ck_indicateur_origine CHECK (origine IN ('MANUELLE', 'AUTOMATIQUE')),
    CONSTRAINT ck_indicateur_poids CHECK (poids BETWEEN 1 AND 3),
    CONSTRAINT ck_indicateur_delai CHECK (delai_saisie_jours IS NULL OR delai_saisie_jours >= 0)
);

CREATE INDEX idx_indicateur_objectif ON public.indicateur (objectif_id);
CREATE INDEX idx_indicateur_processus ON public.indicateur (structure_id);
CREATE INDEX idx_indicateur_direction ON public.indicateur (direction_id);

-- Période attendue de mesure d'un indicateur, générée d'après sa fréquence.
CREATE TABLE public.periode_mesure (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    indicateur_id uuid NOT NULL,
    libelle character varying(50) NOT NULL,
    date_debut date NOT NULL,
    date_fin date NOT NULL,
    date_echeance date NOT NULL,

    CONSTRAINT pk_periode_mesure PRIMARY KEY (id),
    CONSTRAINT uk_periode_mesure_debut UNIQUE (indicateur_id, date_debut),
    CONSTRAINT fk_periode_mesure_indicateur FOREIGN KEY (indicateur_id) REFERENCES public.indicateur (id),
    CONSTRAINT ck_periode_mesure_dates CHECK (date_debut <= date_fin)
);

-- Journal des modifications sensibles : qui a changé quoi, avant et après. Jamais modifié.
CREATE TABLE public.journal_pilotage (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    structure_id uuid NOT NULL,
    entite_type character varying(50) NOT NULL,
    entite_id uuid NOT NULL,
    entite_code character varying(30),
    action character varying(20) NOT NULL,
    champ character varying(50),
    ancienne_valeur text,
    nouvelle_valeur text,

    CONSTRAINT pk_journal_pilotage PRIMARY KEY (id),
    CONSTRAINT ck_journal_pilotage_action CHECK (action IN
        ('CREATION', 'MODIFICATION', 'DESACTIVATION', 'SOUMISSION', 'VALIDATION', 'REJET'))
);

CREATE INDEX idx_journal_pilotage_processus ON public.journal_pilotage (structure_id, created_at DESC);
CREATE INDEX idx_journal_pilotage_entite ON public.journal_pilotage (entite_id);
