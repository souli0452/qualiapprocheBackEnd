--
-- evaluation-service — le programme annuel d'audit, ses demandes de modification et le rapport global.
--
-- Rapport d'observations du module Audit, points 2, 3, 11 et 12. Un audit sans programme ni rapport
-- global garde son fonctionnement d'avant : les deux rattachements sont facultatifs.
--

-- Les décisions du moteur de circuit arrivent par le courtier : un message relivré ne compte qu'une fois.
CREATE TABLE public.message_traite (
    id      uuid      NOT NULL,
    recu_le timestamp NOT NULL,
    CONSTRAINT message_traite_pkey PRIMARY KEY (id)
);

CREATE TABLE public.programme_audit (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    verrou_version bigint NOT NULL DEFAULT 0,
    reference character varying(60) NOT NULL,
    annee integer NOT NULL,
    intitule character varying(255) NOT NULL,
    objectifs text,
    version integer NOT NULL DEFAULT 1,
    statut character varying(20) NOT NULL,
    observation text,
    soumis_le timestamp(6) without time zone,
    approuve_le timestamp(6) without time zone,
    approuve_par character varying(255),

    CONSTRAINT pk_programme_audit PRIMARY KEY (id),
    CONSTRAINT uk_programme_audit_annee UNIQUE (direction_id, annee)
);

CREATE TABLE public.demande_modification_programme (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    verrou_version bigint NOT NULL DEFAULT 0,
    programme_id uuid NOT NULL,
    motif text NOT NULL,
    statut character varying(20) NOT NULL,
    observation text,
    decidee_le timestamp(6) without time zone,
    decidee_par character varying(255),

    CONSTRAINT pk_demande_modification_programme PRIMARY KEY (id),
    CONSTRAINT fk_demande_modification_programme FOREIGN KEY (programme_id) REFERENCES public.programme_audit (id) ON DELETE CASCADE
);
CREATE INDEX idx_demande_modification_programme ON public.demande_modification_programme (programme_id, created_at);

-- Une colonne vide dit « inchangé » : seul ce qui est demandé s'applique à l'approbation.
CREATE TABLE public.ligne_modification_programme (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    demande_id uuid NOT NULL,
    audit_id uuid NOT NULL,
    nature character varying(20) NOT NULL,
    date_debut_prevue date,
    date_fin_prevue date,
    processus_id uuid,
    responsable_equipe_id uuid,
    membres_modifies boolean NOT NULL DEFAULT false,
    membre_equipe_ids text,
    non_appliquee text,

    CONSTRAINT pk_ligne_modification_programme PRIMARY KEY (id),
    CONSTRAINT fk_ligne_modification_demande FOREIGN KEY (demande_id) REFERENCES public.demande_modification_programme (id) ON DELETE CASCADE,
    CONSTRAINT fk_ligne_modification_audit FOREIGN KEY (audit_id) REFERENCES public.audit (id) ON DELETE CASCADE
);
CREATE INDEX idx_ligne_modification_demande ON public.ligne_modification_programme (demande_id);

CREATE TABLE public.rapport_global (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    verrou_version bigint NOT NULL DEFAULT 0,
    reference character varying(60) NOT NULL,
    intitule character varying(255) NOT NULL,
    synthese text,
    recommandations text,
    conclusions text,
    statut character varying(20) NOT NULL,
    etape character varying(255),
    motif_renvoi text,
    soumis_le timestamp(6) without time zone,
    diffuse_le timestamp(6) without time zone,

    CONSTRAINT pk_rapport_global PRIMARY KEY (id)
);
CREATE INDEX idx_rapport_global_direction ON public.rapport_global (direction_id, created_at);

-- Qui a élaboré, vérifié, approuvé ou renvoyé, dans l'ordre : le cartouche du rapport.
CREATE TABLE public.visa_rapport_global (
    rapport_id uuid NOT NULL,
    ordre integer NOT NULL,
    etape character varying(255) NOT NULL,
    favorable boolean NOT NULL,
    auteur_id character varying(255),
    auteur_nom character varying(255),
    commentaire text,
    vise_le timestamp(6) without time zone NOT NULL,

    CONSTRAINT pk_visa_rapport_global PRIMARY KEY (rapport_id, ordre),
    CONSTRAINT fk_visa_rapport_global FOREIGN KEY (rapport_id) REFERENCES public.rapport_global (id) ON DELETE CASCADE
);

ALTER TABLE public.audit ADD COLUMN programme_id uuid;
ALTER TABLE public.audit ADD CONSTRAINT fk_audit_programme FOREIGN KEY (programme_id) REFERENCES public.programme_audit (id);
CREATE INDEX idx_audit_programme ON public.audit (programme_id);
ALTER TABLE public.audit ADD COLUMN rapport_global_id uuid;
ALTER TABLE public.audit ADD CONSTRAINT fk_audit_rapport_global FOREIGN KEY (rapport_global_id) REFERENCES public.rapport_global (id);
CREATE INDEX idx_audit_rapport_global ON public.audit (rapport_global_id);
