--
-- planification-service — V10 : la double validation des résultats.
--
-- Certaines organisations ne laissent pas le pilote valider seul : après lui, une autorité (SG, DG…)
-- confirme. L'option se coche sur l'indicateur, avec la personne qui confirme : chaque indicateur
-- choisit la sienne. Validé par le pilote, le résultat attend sa confirmation (A_CONFIRMER) et ne
-- compte pas encore ; confirmé, il est VALIDE ; refusé, il revient au pilote.
--
-- Rien n'est retiré : les indicateurs existants restent en validation simple.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

ALTER TABLE public.indicateur
    ADD COLUMN double_validation boolean DEFAULT false NOT NULL,
    ADD COLUMN autorite_validation_id character varying(255);

COMMENT ON COLUMN public.indicateur.autorite_validation_id IS 'À double validation, l''utilisateur qui confirme les résultats après le pilote.';

-- À double validation, l'autorité est choisie ; sans, il n'y en a pas.
ALTER TABLE public.indicateur ADD CONSTRAINT ck_indicateur_autorite_validation
    CHECK (double_validation = (autorite_validation_id IS NOT NULL));

CREATE INDEX idx_indicateur_autorite_validation ON public.indicateur (autorite_validation_id)
    WHERE autorite_validation_id IS NOT NULL;

ALTER TABLE public.resultat_mesure
    ADD COLUMN confirme_par_id character varying(255),
    ADD COLUMN confirme_par_nom character varying(255),
    ADD COLUMN date_confirmation timestamp(6) without time zone;

ALTER TABLE public.resultat_mesure DROP CONSTRAINT ck_resultat_mesure_statut;
ALTER TABLE public.resultat_mesure ADD CONSTRAINT ck_resultat_mesure_statut CHECK (statut IN
    ('BROUILLON', 'SOUMIS', 'A_CONFIRMER', 'VALIDE', 'REJETE', 'EN_RECTIFICATION', 'RECTIFIE', 'RECTIFICATION_REFUSEE'));

-- Un résultat qui attend sa confirmation est la version courante de sa période ; une demande de
-- rectification qui l'attend ne l'est pas encore (V9).
DROP INDEX public.ux_resultat_mesure_courant;
CREATE UNIQUE INDEX ux_resultat_mesure_courant ON public.resultat_mesure (periode_mesure_id)
    WHERE statut IN ('VALIDE', 'EN_RECTIFICATION')
       OR (statut IN ('BROUILLON', 'SOUMIS', 'A_CONFIRMER', 'REJETE') AND rectifie_id IS NULL);

DROP INDEX public.ux_resultat_mesure_demande_en_cours;
CREATE UNIQUE INDEX ux_resultat_mesure_demande_en_cours ON public.resultat_mesure (rectifie_id)
    WHERE statut IN ('BROUILLON', 'SOUMIS', 'A_CONFIRMER');

ALTER TABLE public.journal_pilotage DROP CONSTRAINT ck_journal_pilotage_action;
ALTER TABLE public.journal_pilotage ADD CONSTRAINT ck_journal_pilotage_action CHECK (action IN
    ('CREATION', 'MODIFICATION', 'DESACTIVATION', 'SOUMISSION', 'VALIDATION', 'REJET', 'AUTO_VALIDATION', 'RECTIFICATION',
     'CONFIRMATION', 'RENVOI'));
