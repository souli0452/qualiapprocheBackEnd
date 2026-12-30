--
-- planification-service — V22 : les périmètres d'analyse (ISO 31000 §6.3.2).
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--
-- Un périmètre cadrage les analyses : inclusions, exclusions, niveau (une sous-catégorie de
-- risques), période et responsable. Les risques s'y rattachent par clé étrangère ; le texte
-- libre « perimetre » disparaît.

CREATE TABLE public.perimetre_analyse (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,
    libelle character varying(255) NOT NULL,
    niveau_id uuid NOT NULL,
    responsable_id character varying(255),
    responsable_nom character varying(255),
    inclusions text,
    exclusions text,
    periode character varying(100),
    actif boolean DEFAULT true NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CONSTRAINT pk_perimetre_analyse PRIMARY KEY (id),
    CONSTRAINT fk_perimetre_niveau FOREIGN KEY (niveau_id) REFERENCES public.categorie_ro (id)
);

ALTER TABLE public.risque
    ADD COLUMN perimetre_id uuid,
    ADD CONSTRAINT fk_risque_perimetre FOREIGN KEY (perimetre_id) REFERENCES public.perimetre_analyse (id);

ALTER TABLE public.risque DROP COLUMN perimetre;
