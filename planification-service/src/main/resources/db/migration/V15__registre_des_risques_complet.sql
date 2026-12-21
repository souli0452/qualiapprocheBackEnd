--
-- planification-service — V15 : le registre des risques reste ici, à côté du pilotage.
--
-- Il en partage le journal, la numérotation, la cloche, la messagerie et la lecture des
-- processus. V12 à V14 ont créé le registre ; ce script y ajoute ce que le module a gagné depuis :
-- l'archivage des fiches au journal et la cohérence de l'avancement des plans d'action.
-- Les opportunités, les liens de contexte, les indicateurs de risque et les remontées des NC
-- suivent en V16 à V18.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

ALTER TABLE public.risque ADD CONSTRAINT ck_risque_plans
    CHECK (plans_total >= 0 AND plans_soldes >= 0 AND plans_soldes <= plans_total);

ALTER TABLE public.journal_pilotage DROP CONSTRAINT ck_journal_pilotage_action;
ALTER TABLE public.journal_pilotage ADD CONSTRAINT ck_journal_pilotage_action CHECK (action IN
    ('CREATION', 'MODIFICATION', 'DESACTIVATION', 'SOUMISSION', 'VALIDATION', 'REJET', 'AUTO_VALIDATION', 'RECTIFICATION',
     'CONFIRMATION', 'RENVOI', 'REOUVERTURE', 'ARCHIVAGE', 'DESARCHIVAGE'));
