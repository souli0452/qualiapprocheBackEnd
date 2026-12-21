-- Circuits Risques & Opportunités : délais V1, permissions cumulatives et modèles par décision.
ALTER TABLE public.workflow_step
    ADD COLUMN IF NOT EXISTS delai_jours integer,
    ADD COLUMN IF NOT EXISTS role_escalade varchar(100);

ALTER TABLE public.workflow_transition
    ADD COLUMN IF NOT EXISTS required_permission varchar(100),
    ADD COLUMN IF NOT EXISTS email_template_code varchar(255);

ALTER TABLE public.workflow_validation_instance
    ADD COLUMN IF NOT EXISTS etape_entree_le timestamp(6) without time zone,
    ADD COLUMN IF NOT EXISTS r1_envoyee_le timestamp(6) without time zone,
    ADD COLUMN IF NOT EXISTS r2_envoyee_le timestamp(6) without time zone,
    ADD COLUMN IF NOT EXISTS escalade_envoyee_le timestamp(6) without time zone;

UPDATE public.workflow_validation_instance
SET etape_entree_le = COALESCE(started_at, CURRENT_TIMESTAMP)
WHERE etape_entree_le IS NULL;

ALTER TABLE public.workflow_validation_instance
    ALTER COLUMN etape_entree_le SET NOT NULL;

CREATE INDEX IF NOT EXISTS idx_workflow_instance_statut_etape
    ON public.workflow_validation_instance (status, etat_code);

COMMENT ON COLUMN public.workflow_step.delai_jours IS
    'Délai en jours calendaires. Les jours fériés et la suppléance relèvent de la V2.';
