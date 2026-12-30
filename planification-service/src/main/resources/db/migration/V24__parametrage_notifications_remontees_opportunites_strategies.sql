--
-- planification-service — V24 : le paramétrage des remarques de la maquette v1.2.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--
-- Quatre écrans de paramétrage, chacun borné à sa direction :
--   • les règles de notification (diagramme : RegleNotification — événement, destinataires,
--     canal) et les paramètres de suivi et réévaluation ;
--   • les paramètres de réception des remontées NC (diagramme : ParametreRemontee) ;
--   • les critères des opportunités (écrans d'évaluation : Potentiel, Faisabilité, Intérêt) ;
--   • les stratégies de traitement (ISO 31000 §6.5.2).

CREATE TABLE public.regle_notification_risque (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,
    code character varying(10),
    libelle character varying(255) NOT NULL,
    delai_jours integer NOT NULL,
    destinataires text,
    canal character varying(50),
    actif boolean NOT NULL,
    CONSTRAINT pk_regle_notification_risque PRIMARY KEY (id)
);

CREATE TABLE public.parametres_reevaluation (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,
    periode_observation_jours integer NOT NULL DEFAULT 30,
    seuil_reevaluations_sans_succes integer NOT NULL DEFAULT 2,
    CONSTRAINT pk_parametres_reevaluation PRIMARY KEY (id)
);

CREATE TABLE public.parametres_remontee (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,
    etape_question character varying(20) NOT NULL DEFAULT 'SUIVI_RQ',
    reponse_obligatoire boolean NOT NULL DEFAULT true,
    renvoyer_decision_nc boolean NOT NULL DEFAULT true,
    qualifieur character varying(30) NOT NULL DEFAULT 'RESPONSABLE_RISQUES',
    delai_qualification_jours integer NOT NULL DEFAULT 15,
    source_audit boolean NOT NULL DEFAULT false,
    source_reclamation boolean NOT NULL DEFAULT false,
    CONSTRAINT pk_parametres_remontee PRIMARY KEY (id)
);

CREATE TABLE public.reglages_opportunites (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,
    seuil_a_etudier integer NOT NULL DEFAULT 8,
    seuil_prioritaire integer NOT NULL DEFAULT 15,
    CONSTRAINT pk_reglages_opportunites PRIMARY KEY (id)
);

CREATE TABLE public.opp_echelle_potentiel (
    reglages_id uuid NOT NULL,
    rang integer NOT NULL,
    libelle character varying(100) NOT NULL
);

CREATE TABLE public.opp_echelle_faisabilite (
    reglages_id uuid NOT NULL,
    rang integer NOT NULL,
    libelle character varying(100) NOT NULL
);

CREATE TABLE public.opp_echelle_interet (
    reglages_id uuid NOT NULL,
    rang integer NOT NULL,
    libelle character varying(100) NOT NULL
);

ALTER TABLE public.opp_echelle_potentiel
    ADD CONSTRAINT fk_opp_potentiel_reglages FOREIGN KEY (reglages_id) REFERENCES public.reglages_opportunites (id);
ALTER TABLE public.opp_echelle_faisabilite
    ADD CONSTRAINT fk_opp_faisabilite_reglages FOREIGN KEY (reglages_id) REFERENCES public.reglages_opportunites (id);
ALTER TABLE public.opp_echelle_interet
    ADD CONSTRAINT fk_opp_interet_reglages FOREIGN KEY (reglages_id) REFERENCES public.reglages_opportunites (id);

CREATE TABLE public.strategie_traitement (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,
    code character varying(20) NOT NULL,
    libelle character varying(255) NOT NULL,
    correspondance_iso text,
    action_obligatoire boolean NOT NULL,
    actif boolean NOT NULL,
    ordre integer NOT NULL,
    CONSTRAINT pk_strategie_traitement PRIMARY KEY (id)
);
