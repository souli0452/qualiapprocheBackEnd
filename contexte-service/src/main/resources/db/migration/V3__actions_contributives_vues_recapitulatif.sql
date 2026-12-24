--
-- contexte-service — V3 : actions contributives, vues enregistrées du registre, récapitulatif quotidien.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

-- L'action d'un enjeu qu'un autre cite. Elle garde sa seule origine, et n'avance que celle-ci (RG-ENJ-163).
CREATE TABLE public.enj_action_contributive (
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
    action_id uuid NOT NULL,

    CONSTRAINT pk_enj_action_contributive PRIMARY KEY (id),
    CONSTRAINT uk_enj_action_contributive UNIQUE (enjeu_id, action_id),
    CONSTRAINT fk_enj_action_contributive_enjeu FOREIGN KEY (enjeu_id) REFERENCES public.enj_enjeu (id),
    CONSTRAINT fk_enj_action_contributive_action FOREIGN KEY (action_id) REFERENCES public.enj_action (id)
);
CREATE INDEX idx_enj_action_contributive_action ON public.enj_action_contributive (action_id);

-- Les filtres du registre qu'une personne garde sous un nom ; elle seule les voit.
CREATE TABLE public.enj_vue (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    utilisateur_id character varying(255) NOT NULL,
    nom character varying(80) NOT NULL,
    filtres text NOT NULL,

    CONSTRAINT pk_enj_vue PRIMARY KEY (id),
    CONSTRAINT uk_enj_vue UNIQUE (direction_id, utilisateur_id, nom)
);

ALTER TABLE public.enj_configuration
    ADD COLUMN recapitulatif_quotidien boolean DEFAULT false NOT NULL,
    -- Le jour du dernier envoi : une ronde répétée n'écrit pas deux fois.
    ADD COLUMN dernier_recapitulatif date;
