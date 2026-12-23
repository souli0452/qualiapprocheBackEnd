--
-- planification-service — V21 : les actions des risques et des opportunités, tenues par le module.
--
-- Elles vivaient dans amelioration-service, avec celles des non-conformités. Le module tient désormais
-- les siennes ; son compte d'actions se calcule ici et n'a plus à être daté.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

CREATE TABLE public.action_risque (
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
    numero character varying(20),
    intitule character varying(200) NOT NULL,
    description text,
    processus_id uuid,
    processus_libelle character varying(255),
    responsable_id uuid,
    responsable_nom character varying(255),
    date_echeance date,
    date_realisation date,
    critere_efficacite text,
    constat_efficacite text,
    statut character varying(25) NOT NULL,
    motif_annulation text,
    workflow_id uuid,
    engagee_le date,
    dernier_rappel date,
    derniere_relance date,
    verrou_version bigint DEFAULT 0 NOT NULL,

    CONSTRAINT pk_action_risque PRIMARY KEY (id),
    CONSTRAINT uk_action_risque_numero UNIQUE (direction_id, numero),
    CONSTRAINT fk_action_risque_dossier FOREIGN KEY (risque_id) REFERENCES public.risque (id),
    CONSTRAINT ck_action_risque_statut CHECK (statut IN ('BROUILLON', 'A_REALISER', 'A_REAFFECTER', 'REALISATION_A_VERIFIER',
        'EFFICACITE_A_MESURER', 'SOLDEE', 'ANNULEE')),
    CONSTRAINT ck_action_risque_annulation CHECK (statut <> 'ANNULEE' OR motif_annulation IS NOT NULL)
);
CREATE INDEX idx_action_risque_dossier ON public.action_risque (risque_id);
CREATE INDEX idx_action_risque_responsable ON public.action_risque (responsable_id);
CREATE INDEX idx_action_risque_echeance ON public.action_risque (statut, date_echeance);

CREATE TABLE public.action_opportunite (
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
    numero character varying(20),
    intitule character varying(200) NOT NULL,
    description text,
    processus_id uuid,
    processus_libelle character varying(255),
    responsable_id uuid,
    responsable_nom character varying(255),
    date_echeance date,
    date_realisation date,
    critere_efficacite text,
    constat_efficacite text,
    statut character varying(25) NOT NULL,
    motif_annulation text,
    workflow_id uuid,
    engagee_le date,
    dernier_rappel date,
    derniere_relance date,
    verrou_version bigint DEFAULT 0 NOT NULL,

    CONSTRAINT pk_action_opportunite PRIMARY KEY (id),
    CONSTRAINT uk_action_opportunite_numero UNIQUE (direction_id, numero),
    CONSTRAINT fk_action_opportunite_dossier FOREIGN KEY (opportunite_id) REFERENCES public.opportunite (id),
    CONSTRAINT ck_action_opportunite_statut CHECK (statut IN ('BROUILLON', 'A_REALISER', 'A_REAFFECTER', 'REALISATION_A_VERIFIER',
        'EFFICACITE_A_MESURER', 'SOLDEE', 'ANNULEE')),
    CONSTRAINT ck_action_opportunite_annulation CHECK (statut <> 'ANNULEE' OR motif_annulation IS NOT NULL)
);
CREATE INDEX idx_action_opportunite_dossier ON public.action_opportunite (opportunite_id);
CREATE INDEX idx_action_opportunite_responsable ON public.action_opportunite (responsable_id);
CREATE INDEX idx_action_opportunite_echeance ON public.action_opportunite (statut, date_echeance);

-- L'action est d'un risque ou d'une opportunité : la référence ne peut pas être une clé étrangère.
CREATE TABLE public.piece_action_ro (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    action_id uuid NOT NULL,
    nom character varying(255) NOT NULL,
    ext character varying(20),
    type character varying(150),
    url character varying(500) NOT NULL,

    CONSTRAINT pk_piece_action_ro PRIMARY KEY (id)
);
CREATE INDEX idx_piece_action_ro_action ON public.piece_action_ro (action_id);

ALTER TABLE public.risque DROP COLUMN plans_releves_le;
ALTER TABLE public.opportunite DROP COLUMN plans_releves_le;
