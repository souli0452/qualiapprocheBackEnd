--
-- planification-service — V5 : les alertes de pilotage (M15, phase 4).
--
-- Une alerte est détectée par le moteur d'alertes, après chaque calcul et chaque matin, sur un
-- objet du processus : un indicateur, une période de mesure, un résultat — puis, avec les
-- modules voisins, une NC, un plan d'action, un audit, une demande documentaire. Une seule alerte
-- en vie (ACTIVE ou TRAITEE) par règle et par objet ; elle est levée d'elle-même quand sa
-- condition disparaît.
--
-- message_sortant : la boîte d'envoi du service (common, BoiteDEnvoi) — dépôts dans la cloche et
-- courriels, publiés sur le courtier après la transaction, rejoués s'il était injoignable.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

CREATE TABLE public.message_sortant (
    id                     uuid         NOT NULL,
    destination            varchar(200) NOT NULL,
    type                   varchar(64)  NOT NULL,
    contenu                text         NOT NULL,
    statut                 varchar(16)  NOT NULL,
    tentatives             integer      NOT NULL DEFAULT 0,
    prochaine_tentative_at timestamp    NOT NULL,
    derniere_erreur        text,
    cree_le                timestamp    NOT NULL,
    publie_le              timestamp,
    CONSTRAINT message_sortant_pkey PRIMARY KEY (id),
    CONSTRAINT ck_message_sortant_statut CHECK (statut IN ('A_PUBLIER', 'EN_COURS', 'PUBLIE'))
);

CREATE INDEX idx_message_sortant_echeance ON public.message_sortant (statut, prochaine_tentative_at);

CREATE TABLE public.alerte_pilotage (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    type_alerte_id uuid NOT NULL,
    type_code character varying(30) NOT NULL,
    niveau_alerte_id uuid NOT NULL,
    structure_id uuid NOT NULL,
    objet_type character varying(30) NOT NULL,
    objet_id uuid NOT NULL,
    message character varying(500) NOT NULL,
    date_detection timestamp(6) without time zone NOT NULL,
    statut character varying(12) NOT NULL,
    date_resolution timestamp(6) without time zone,
    traitee_par_id character varying(255),
    traitee_par_nom character varying(255),
    notifiee boolean DEFAULT false NOT NULL,

    CONSTRAINT pk_alerte_pilotage PRIMARY KEY (id),
    CONSTRAINT fk_alerte_pilotage_type FOREIGN KEY (type_alerte_id) REFERENCES public.type_alerte (id),
    CONSTRAINT fk_alerte_pilotage_niveau FOREIGN KEY (niveau_alerte_id) REFERENCES public.niveau_alerte (id),
    CONSTRAINT ck_alerte_pilotage_statut CHECK (statut IN ('ACTIVE', 'TRAITEE', 'LEVEE_AUTO')),
    CONSTRAINT ck_alerte_pilotage_objet CHECK (objet_type IN ('INDICATEUR', 'PERIODE_MESURE', 'RESULTAT_MESURE',
        'NON_CONFORMITE', 'PLAN_ACTION', 'AUDIT', 'DEMANDE_DOCUMENT'))
);

-- Une seule alerte en vie par règle et par objet.
CREATE UNIQUE INDEX uk_alerte_pilotage_en_vie ON public.alerte_pilotage (type_alerte_id, objet_id)
    WHERE statut IN ('ACTIVE', 'TRAITEE');
CREATE INDEX idx_alerte_pilotage_processus ON public.alerte_pilotage (structure_id, statut);
