--
-- planification-service — V20 : les catégories paramétrables des risques et des opportunités (UC-05).
--
-- Une liste par direction, sur deux niveaux (catégorie, sous-catégorie), livrée à la première
-- lecture puis adaptée par l'administrateur. Une catégorie utilisée ne se supprime pas : elle se
-- retire. Les fiches pointent vers leur catégorie et en recopient le chemin pour l'affichage ;
-- l'ancien texte libre devient cette recopie.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

CREATE TABLE public.categorie_ro (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    libelle character varying(100) NOT NULL,
    description character varying(500),
    type character varying(15) NOT NULL,
    parent_id uuid,
    ordre integer DEFAULT 0 NOT NULL,
    active boolean DEFAULT true NOT NULL,
    version bigint DEFAULT 0 NOT NULL,

    CONSTRAINT pk_categorie_ro PRIMARY KEY (id),
    CONSTRAINT fk_categorie_ro_parent FOREIGN KEY (parent_id) REFERENCES public.categorie_ro (id),
    CONSTRAINT ck_categorie_ro_type CHECK (type IN ('RISQUE', 'OPPORTUNITE', 'LES_DEUX')),
    CONSTRAINT ck_categorie_ro_parent CHECK (parent_id IS NULL OR parent_id <> id)
);

-- Pas deux libellés identiques au même niveau d'une direction, sans tenir compte de la casse.
CREATE UNIQUE INDEX uk_categorie_ro_libelle ON public.categorie_ro
    (direction_id, COALESCE(parent_id, '00000000-0000-0000-0000-000000000000'::uuid), lower(libelle));
CREATE INDEX idx_categorie_ro_direction ON public.categorie_ro (direction_id, ordre);

ALTER TABLE public.risque ADD COLUMN categorie_id uuid;
ALTER TABLE public.risque ALTER COLUMN categorie TYPE character varying(205);
ALTER TABLE public.risque ADD CONSTRAINT fk_risque_categorie FOREIGN KEY (categorie_id) REFERENCES public.categorie_ro (id);
CREATE INDEX idx_risque_categorie ON public.risque (categorie_id);

ALTER TABLE public.opportunite ADD COLUMN categorie_id uuid;
ALTER TABLE public.opportunite ADD COLUMN categorie character varying(205);
ALTER TABLE public.opportunite ADD CONSTRAINT fk_opportunite_categorie FOREIGN KEY (categorie_id)
    REFERENCES public.categorie_ro (id);
CREATE INDEX idx_opportunite_categorie ON public.opportunite (categorie_id);
