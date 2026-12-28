--
-- evaluation-service — l'historique des audits, et les rubriques que l'équipe ajoute au rapport.
--
-- Rapport d'observations du module Audit, points 4 et 7. L'historique ne porte pas de clé
-- étrangère vers l'audit : un audit supprimé garde sa trace.
--
CREATE TABLE public.journal_audit (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    audit_id uuid NOT NULL,
    audit_reference character varying(60),
    objet character varying(30) NOT NULL,
    action character varying(20) NOT NULL,
    champ character varying(60),
    ancienne_valeur text,
    nouvelle_valeur text,
    motif text,

    CONSTRAINT pk_journal_audit PRIMARY KEY (id)
);
CREATE INDEX idx_journal_audit ON public.journal_audit (audit_id, created_at);

CREATE TABLE public.rubrique_rapport (
    audit_id uuid NOT NULL,
    ordre integer NOT NULL,
    titre character varying(255) NOT NULL,
    contenu text,

    CONSTRAINT pk_rubrique_rapport PRIMARY KEY (audit_id, ordre),
    CONSTRAINT fk_rubrique_rapport_audit FOREIGN KEY (audit_id) REFERENCES public.audit (id) ON DELETE CASCADE
);
