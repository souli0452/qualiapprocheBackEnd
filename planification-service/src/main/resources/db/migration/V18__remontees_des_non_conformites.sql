--
-- planification-service — V18 : les remontées des non-conformités vers le registre des risques.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

CREATE TABLE public.proposition_remontee (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid NOT NULL,
    reference character varying(20) NOT NULL,
    declaration_id uuid NOT NULL,
    non_conformite_id uuid NOT NULL,
    numero_nc character varying(100) NOT NULL,
    type_initial character varying(20) NOT NULL,
    type_retenu character varying(20) NOT NULL,
    intitule character varying(255) NOT NULL,
    evenement_redoute_ou_benefice text,
    cause text,
    consequence_ou_gain text,
    niveau_pressenti character varying(20),
    risque_existant_proche_id uuid,
    risque_existant_proche_reference character varying(255),
    declare_par_id character varying(255) NOT NULL,
    declare_par_nom character varying(255),
    declaree_le timestamp with time zone,
    recue_le timestamp with time zone NOT NULL,
    echeance_qualification_le timestamp with time zone NOT NULL,
    statut character varying(20) NOT NULL,
    qualifieur_id character varying(255),
    qualifieur_nom character varying(255),
    qualifiee_le timestamp with time zone,
    motif text,
    element_id uuid,
    element_reference character varying(255),
    alerte_hors_delai_le timestamp with time zone,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT pk_proposition_remontee PRIMARY KEY (id),
    CONSTRAINT uk_proposition_remontee_declaration UNIQUE (declaration_id),
    CONSTRAINT uk_proposition_remontee_reference UNIQUE (direction_id, reference),
    CONSTRAINT ck_proposition_remontee_type_initial CHECK (type_initial IN ('RISQUE', 'OPPORTUNITE')),
    CONSTRAINT ck_proposition_remontee_type_retenu CHECK (type_retenu IN ('RISQUE', 'OPPORTUNITE')),
    CONSTRAINT ck_proposition_remontee_niveau CHECK (niveau_pressenti IS NULL
        OR niveau_pressenti IN ('FAIBLE', 'MODERE', 'ELEVE', 'CRITIQUE')),
    CONSTRAINT ck_proposition_remontee_statut CHECK (statut IN
        ('A_QUALIFIER', 'INTEGRE', 'RATTACHE', 'REQUALIFIEE', 'REJETE'))
);

CREATE INDEX idx_proposition_remontee_direction ON public.proposition_remontee (direction_id, recue_le DESC);
CREATE INDEX idx_proposition_remontee_statut ON public.proposition_remontee (direction_id, statut, recue_le DESC);
CREATE INDEX idx_proposition_remontee_nc ON public.proposition_remontee (non_conformite_id);
CREATE INDEX idx_proposition_remontee_echeance ON public.proposition_remontee (echeance_qualification_le)
    WHERE statut = 'A_QUALIFIER';

CREATE TABLE public.remontee_rattachement (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid NOT NULL,
    proposition_id uuid NOT NULL,
    risque_id uuid NOT NULL,
    non_conformite_id uuid NOT NULL,
    numero_nc character varying(100) NOT NULL,
    cause text,
    rattache_le timestamp with time zone NOT NULL,
    CONSTRAINT pk_remontee_rattachement PRIMARY KEY (id),
    CONSTRAINT fk_remontee_rattachement_proposition FOREIGN KEY (proposition_id)
        REFERENCES public.proposition_remontee (id),
    CONSTRAINT uk_remontee_rattachement UNIQUE (proposition_id, risque_id, non_conformite_id)
);

CREATE INDEX idx_remontee_rattachement_risque ON public.remontee_rattachement (risque_id);
