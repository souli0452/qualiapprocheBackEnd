-- Le délai d'une étape se compte en jours ouvrés ou calendaires, au choix de l'étape.
--
-- Les délais eux-mêmes viennent des circuits livrés, semés au premier démarrage.
ALTER TABLE public.workflow_step
    ADD COLUMN delai_ouvre boolean NOT NULL DEFAULT false;

COMMENT ON COLUMN public.workflow_step.delai_jours IS
    'Délai en jours, ouvrés ou calendaires selon delai_ouvre. Les jours fériés relèvent de la V2.';
