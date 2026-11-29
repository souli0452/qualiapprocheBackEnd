--
-- planification-service — V6 : les NC déclarées depuis le pilotage (M15, phase 5).
--
-- Le lien entre un écart d'indicateur et la NC qu'il a fait déclarer (UC-17). La NC elle-même vit
-- dans le module Non-conformités, créée par son API et traitée dans son circuit ; ici n'en reste
-- que l'identifiant et le numéro. Une seule déclaration par indicateur et par période en écart :
-- c'est ce qui empêche de déclarer deux fois le même écart.
--
-- La période (et non l'évaluation, recalculée à chaque validation) est gardée comme repère de l'écart.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

CREATE TABLE public.declenchement_nc (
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
    periode_mesure_id uuid NOT NULL,
    structure_id uuid NOT NULL,
    alerte_pilotage_id uuid,
    non_conformite_id uuid NOT NULL,
    numero_nc character varying(60),
    declenche_par_id character varying(255) NOT NULL,
    declenche_par_nom character varying(255),
    date_declenchement timestamp(6) without time zone NOT NULL,

    CONSTRAINT pk_declenchement_nc PRIMARY KEY (id),
    CONSTRAINT uk_declenchement_nc_ecart UNIQUE (indicateur_id, periode_mesure_id),
    CONSTRAINT fk_declenchement_nc_indicateur FOREIGN KEY (indicateur_id) REFERENCES public.indicateur (id),
    CONSTRAINT fk_declenchement_nc_periode FOREIGN KEY (periode_mesure_id) REFERENCES public.periode_mesure (id),
    CONSTRAINT fk_declenchement_nc_alerte FOREIGN KEY (alerte_pilotage_id) REFERENCES public.alerte_pilotage (id)
);

CREATE INDEX idx_declenchement_nc_processus ON public.declenchement_nc (structure_id);
