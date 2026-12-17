--
-- planification-service — V13 : la réouverture d'un risque (réponse C10).
--
-- Un risque sous surveillance ou clos a terminé son circuit ; le rouvrir ouvre une nouvelle
-- instance du circuit de revue, qui commence à la réévaluation. Pour qu'une revue ne se conclue
-- pas sur la cotation précédente, la fiche retient quand l'étape de réévaluation s'est ouverte et
-- quand la criticité actuelle a été cotée pour la dernière fois.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

ALTER TABLE public.risque ADD COLUMN reevaluation_ouverte_le timestamp with time zone;
ALTER TABLE public.risque ADD COLUMN actuelle_cotee_le timestamp with time zone;

-- La ronde des revues cherche les risques sous surveillance dont la revue est échue.
CREATE INDEX idx_risque_revue_echue ON public.risque (date_prochaine_revue)
    WHERE statut = 'SOUS_SURVEILLANCE' AND NOT archive;

-- La réouverture entre au journal comme action propre.
ALTER TABLE public.journal_pilotage DROP CONSTRAINT ck_journal_pilotage_action;
ALTER TABLE public.journal_pilotage ADD CONSTRAINT ck_journal_pilotage_action CHECK (action IN
    ('CREATION', 'MODIFICATION', 'DESACTIVATION', 'SOUMISSION', 'VALIDATION', 'REJET', 'AUTO_VALIDATION', 'RECTIFICATION',
     'CONFIRMATION', 'RENVOI', 'REOUVERTURE'));
