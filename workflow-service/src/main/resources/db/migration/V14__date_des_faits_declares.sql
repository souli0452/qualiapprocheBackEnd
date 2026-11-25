-- Les faits arrivent désormais par le courtier, qui peut livrer dans le désordre : chaque fait
-- garde l'instant de sa dernière déclaration appliquée (« PLANS_SOLDES=1732540000000,… »), et une
-- déclaration plus ancienne est ignorée.
ALTER TABLE public.workflow_validation_instance ADD COLUMN faits_declares_le character varying(2000);
