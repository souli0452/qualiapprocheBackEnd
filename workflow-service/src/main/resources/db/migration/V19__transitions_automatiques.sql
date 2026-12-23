-- Une décision que le moteur prend seul, quand le fait qu'elle attend vient d'être établi : un risque
-- passe en suivi dès que sa dernière action est soldée, sans qu'on ait à venir le constater.
ALTER TABLE public.workflow_transition
    ADD COLUMN automatique boolean NOT NULL DEFAULT false;

COMMENT ON COLUMN public.workflow_transition.automatique IS
    'Franchie par le moteur dès que condition_requise est établie. Sans condition, sans effet.';
