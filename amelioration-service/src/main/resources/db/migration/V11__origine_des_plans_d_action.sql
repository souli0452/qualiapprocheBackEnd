-- Un plan d'action ne naît plus seulement d'une non-conformité : un risque, une opportunité, puis
-- un audit en engagent aussi. L'origine devient (type_source, source_id) ; non_conforme_id reste
-- renseigné pour les plans de non-conformité, que tout le code existant lit encore.
ALTER TABLE public.plan_action ADD COLUMN type_source character varying(20);
ALTER TABLE public.plan_action ADD COLUMN source_id uuid;
ALTER TABLE public.plan_action ADD COLUMN source_reference character varying(100);

UPDATE public.plan_action
   SET type_source = 'NC', source_id = non_conforme_id, source_reference = numero_nc
 WHERE non_conforme_id IS NOT NULL;

ALTER TABLE public.plan_action ADD CONSTRAINT ck_plan_action_type_source
    CHECK (type_source IN ('NC', 'RISQUE', 'OPPORTUNITE', 'AUDIT'));
-- Une source sans type, ou l'inverse, ne désignerait rien.
ALTER TABLE public.plan_action ADD CONSTRAINT ck_plan_action_source_complete
    CHECK ((type_source IS NULL) = (source_id IS NULL));

CREATE INDEX idx_plan_action_source ON public.plan_action (type_source, source_id);
