--
-- planification-service — V16 : les opportunités (module Risques et opportunités).
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

-- Cycle des opportunités (annexe A3) : fiche, cotations, bénéfices et liens vers les risques.

CREATE TABLE public.opportunite (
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
    description text,
    processus_id uuid NOT NULL,
    processus_libelle character varying(255),
    porteur_id character varying(255),
    porteur_nom character varying(255),
    responsable_id character varying(255),
    responsable_nom character varying(255),
    benefice_attendu text,
    indicateur character varying(255),
    unite character varying(50),
    valeur_base numeric(19, 4),
    valeur_cible numeric(19, 4),
    valeur_actuelle numeric(19, 4),
    derniere_mesure_le date,
    benefices_mesures boolean DEFAULT false NOT NULL,
    statut character varying(30) NOT NULL,
    strategie character varying(20),
    date_reexamen date,
    motif_abandon text,
    score integer,
    priorite character varying(20),
    plans_total integer DEFAULT 0 NOT NULL,
    plans_soldes integer DEFAULT 0 NOT NULL,
    plans_releves_le timestamp with time zone,
    faits character varying(500),
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT pk_opportunite PRIMARY KEY (id),
    CONSTRAINT uk_opportunite_reference UNIQUE (direction_id, reference),
    CONSTRAINT ck_opportunite_statut CHECK (statut IN ('BROUILLON', 'IDENTIFIEE', 'EVALUEE',
        'EN_CONCRETISATION', 'EN_ATTENTE', 'REALISEE', 'ABANDONNEE')),
    CONSTRAINT ck_opportunite_strategie CHECK (strategie IS NULL
        OR strategie IN ('EXPLOITER', 'PARTAGER', 'AMELIORER')),
    CONSTRAINT ck_opportunite_priorite CHECK (priorite IS NULL OR priorite IN ('FAIBLE', 'A_ETUDIER', 'PRIORITAIRE')),
    CONSTRAINT ck_opportunite_plans CHECK (plans_total >= 0 AND plans_soldes >= 0 AND plans_soldes <= plans_total),
    CONSTRAINT ck_opportunite_indicateur CHECK (valeur_base IS NULL OR valeur_cible IS NULL
        OR valeur_base <> valeur_cible)
);

CREATE INDEX idx_opportunite_direction ON public.opportunite (direction_id, reference);
CREATE INDEX idx_opportunite_processus ON public.opportunite (processus_id);
CREATE INDEX idx_opportunite_reexamen ON public.opportunite (date_reexamen)
    WHERE statut = 'EN_ATTENTE' AND date_reexamen IS NOT NULL;

CREATE TABLE public.opportunite_risque (
    opportunite_id uuid NOT NULL,
    risque_id uuid NOT NULL,
    CONSTRAINT pk_opportunite_risque PRIMARY KEY (opportunite_id, risque_id),
    CONSTRAINT fk_opportunite_risque_opportunite FOREIGN KEY (opportunite_id) REFERENCES public.opportunite (id),
    CONSTRAINT fk_opportunite_risque_risque FOREIGN KEY (risque_id) REFERENCES public.risque (id)
);

CREATE INDEX idx_opportunite_risque_risque ON public.opportunite_risque (risque_id);

CREATE TABLE public.cotation_opportunite (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,
    opportunite_id uuid NOT NULL,
    attractivite integer NOT NULL,
    faisabilite integer NOT NULL,
    score integer NOT NULL,
    priorite character varying(20) NOT NULL,
    commentaire text,
    CONSTRAINT pk_cotation_opportunite PRIMARY KEY (id),
    CONSTRAINT fk_cotation_opportunite_opportunite FOREIGN KEY (opportunite_id) REFERENCES public.opportunite (id),
    CONSTRAINT ck_cotation_opportunite_axes CHECK (attractivite BETWEEN 1 AND 5 AND faisabilite BETWEEN 1 AND 5),
    CONSTRAINT ck_cotation_opportunite_score CHECK (score = attractivite * faisabilite),
    CONSTRAINT ck_cotation_opportunite_priorite CHECK (priorite IN ('FAIBLE', 'A_ETUDIER', 'PRIORITAIRE')
        AND ((score >= 15 AND priorite = 'PRIORITAIRE')
            OR (score BETWEEN 8 AND 14 AND priorite = 'A_ETUDIER')
            OR (score < 8 AND priorite = 'FAIBLE')))
);

CREATE INDEX idx_cotation_opportunite ON public.cotation_opportunite (opportunite_id, created_at DESC);

CREATE TABLE public.mesure_benefice (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,
    opportunite_id uuid NOT NULL,
    mesure_le date NOT NULL,
    valeur numeric(19, 4) NOT NULL,
    jauge numeric(5, 2) NOT NULL,
    commentaire text,
    CONSTRAINT pk_mesure_benefice PRIMARY KEY (id),
    CONSTRAINT fk_mesure_benefice_opportunite FOREIGN KEY (opportunite_id) REFERENCES public.opportunite (id),
    CONSTRAINT ck_mesure_benefice_jauge CHECK (jauge BETWEEN 0 AND 100)
);

CREATE INDEX idx_mesure_benefice ON public.mesure_benefice (opportunite_id, mesure_le DESC, created_at DESC);
