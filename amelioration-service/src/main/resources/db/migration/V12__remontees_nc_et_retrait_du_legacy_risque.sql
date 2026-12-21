-- UC-34/35 : brouillons et retours de qualification des remontées déclarées à la clôture d'une NC.
ALTER TABLE public.quali_nc
    ADD COLUMN aucun_risque_identifie boolean;

CREATE TABLE public.declaration_remontee (
    id                                 uuid         NOT NULL,
    created_at                         timestamp,
    update_at                          timestamp,
    created_by_id                      varchar(255),
    update_by_id                       varchar(255),
    current_user_full_name             varchar(255),
    current_user_email                 varchar(255),
    current_user_structure             varchar(255),
    direction_id                       uuid,
    non_conformite_id                  uuid         NOT NULL,
    type                               varchar(20),
    intitule                           varchar(255),
    evenement_redoute_ou_benefice      text,
    cause                              text,
    consequence_ou_gain                text,
    niveau_pressenti                   varchar(20),
    risque_existant_proche_id          uuid,
    risque_existant_proche_reference   varchar(255),
    statut                             varchar(20)  NOT NULL,
    declare_par_id                     varchar(255),
    declare_par_nom                    varchar(255),
    declaree_le                        timestamp,
    decision_retour                    varchar(20),
    element_id                         uuid,
    reference_retour                   varchar(255),
    type_retenu                        varchar(20),
    motif_retour                       text,
    traitee_le                         timestamp,
    CONSTRAINT declaration_remontee_pkey PRIMARY KEY (id),
    CONSTRAINT fk_declaration_remontee_nc FOREIGN KEY (non_conformite_id)
        REFERENCES public.quali_nc (id) ON DELETE CASCADE,
    CONSTRAINT ck_declaration_remontee_type CHECK (type IS NULL OR type IN ('RISQUE', 'OPPORTUNITE')),
    CONSTRAINT ck_declaration_remontee_niveau CHECK (
        niveau_pressenti IS NULL OR niveau_pressenti IN ('FAIBLE', 'MODERE', 'ELEVE', 'CRITIQUE')),
    CONSTRAINT ck_declaration_remontee_statut CHECK (
        statut IN ('BROUILLON', 'A_QUALIFIER', 'INTEGRE', 'RATTACHE', 'REQUALIFIEE', 'REJETE')),
    CONSTRAINT ck_declaration_remontee_decision CHECK (
        decision_retour IS NULL OR decision_retour IN ('A_QUALIFIER', 'INTEGRE', 'RATTACHE', 'REQUALIFIEE', 'REJETE')),
    CONSTRAINT ck_declaration_remontee_type_retenu CHECK (
        type_retenu IS NULL OR type_retenu IN ('RISQUE', 'OPPORTUNITE'))
);

CREATE INDEX idx_declaration_remontee_nc ON public.declaration_remontee (non_conformite_id, created_at);

-- C13 : retrait structurel de l'ancien registre local et de ses liaisons aux actions.
-- Aucune reprise de données n'est tentée ici : le volume et la signification de STATUS_1 à
-- STATUS_3 doivent être établis sur chaque environnement, puis les données utiles reprises
-- vers contexte-service avant l'exécution de cette migration.
DROP TABLE public.action_risque;
DROP TABLE public.risque;
