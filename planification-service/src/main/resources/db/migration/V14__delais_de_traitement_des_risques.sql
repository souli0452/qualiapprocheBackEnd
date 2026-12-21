--
-- planification-service — V14 : le délai de traitement d'un risque (réponse C8).
--
-- L'échéance est calculée à l'entrée en traitement, d'après la criticité courante et les délais
-- de la direction. Elle est figée pendant ce traitement et effacée à sa sortie.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

ALTER TABLE public.risque ADD COLUMN date_echeance_traitement date;

CREATE INDEX idx_risque_traitement_echu ON public.risque (date_echeance_traitement)
    WHERE statut = 'EN_TRAITEMENT' AND NOT archive AND date_echeance_traitement IS NOT NULL;
