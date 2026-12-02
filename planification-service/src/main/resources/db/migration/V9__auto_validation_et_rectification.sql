--
-- planification-service — V9 : l'auto-validation du pilote et la rectification d'un résultat validé.
--
-- Note « Circuit de validation en cas de modification » :
--   * le pilote qui saisit lui-même valide d'un geste : le résultat porte la trace « auto-validé » ;
--   * une valeur validée ne se modifie jamais : on en demande la rectification. La demande est une
--     nouvelle version du résultat de la même période, qui suit le circuit de validation. Acceptée,
--     elle devient la version validée et l'ancienne passe à RECTIFIE, conservée hors des calculs ;
--     refusée, elle reste au dossier (RECTIFICATION_REFUSEE) et l'ancienne redevient VALIDE.
--
-- Rien n'est retiré : les lignes existantes deviennent la version 1 de leur période.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

ALTER TABLE public.resultat_mesure ALTER COLUMN statut TYPE character varying(25);

ALTER TABLE public.resultat_mesure
    ADD COLUMN numero_version integer DEFAULT 1 NOT NULL,
    ADD COLUMN rectifie_id uuid,
    ADD COLUMN motif_rectification text,
    ADD COLUMN auto_valide boolean DEFAULT false NOT NULL,
    ADD COLUMN decision_qualite boolean DEFAULT false NOT NULL;

COMMENT ON COLUMN public.resultat_mesure.rectifie_id IS 'La version que cette demande de rectification remplace.';
COMMENT ON COLUMN public.resultat_mesure.decision_qualite IS 'Demande du pilote lui-même : c''est le responsable qualité qui décide.';

ALTER TABLE public.resultat_mesure
    ADD CONSTRAINT fk_resultat_mesure_rectifie FOREIGN KEY (rectifie_id) REFERENCES public.resultat_mesure (id);

ALTER TABLE public.resultat_mesure DROP CONSTRAINT ck_resultat_mesure_statut;
ALTER TABLE public.resultat_mesure ADD CONSTRAINT ck_resultat_mesure_statut CHECK (statut IN
    ('BROUILLON', 'SOUMIS', 'VALIDE', 'REJETE', 'EN_RECTIFICATION', 'RECTIFIE', 'RECTIFICATION_REFUSEE'));

-- Une demande de rectification porte la version qu'elle remplace ; une première saisie n'en porte pas.
ALTER TABLE public.resultat_mesure ADD CONSTRAINT ck_resultat_mesure_rectification CHECK (
    (rectifie_id IS NULL) = (motif_rectification IS NULL)
    AND (statut <> 'RECTIFICATION_REFUSEE' OR rectifie_id IS NOT NULL));

-- Plusieurs versions par période désormais : l'unicité porte sur le numéro de version...
ALTER TABLE public.resultat_mesure DROP CONSTRAINT uk_resultat_mesure_periode;
CREATE UNIQUE INDEX ux_resultat_mesure_version ON public.resultat_mesure (periode_mesure_id, numero_version);

-- ... et sur la version courante : une seule par période, celle qui compte ou qui est en cours de
-- saisie. Une demande de rectification en cours n'en est pas une : l'ancienne valeur compte encore.
CREATE UNIQUE INDEX ux_resultat_mesure_courant ON public.resultat_mesure (periode_mesure_id)
    WHERE statut IN ('VALIDE', 'EN_RECTIFICATION')
       OR (statut IN ('BROUILLON', 'SOUMIS', 'REJETE') AND rectifie_id IS NULL);

-- Une seule demande en cours par version.
CREATE UNIQUE INDEX ux_resultat_mesure_demande_en_cours ON public.resultat_mesure (rectifie_id)
    WHERE statut IN ('BROUILLON', 'SOUMIS');

CREATE INDEX idx_resultat_mesure_periode ON public.resultat_mesure (periode_mesure_id);

-- Le journal nomme les deux nouveaux gestes.
ALTER TABLE public.journal_pilotage DROP CONSTRAINT ck_journal_pilotage_action;
ALTER TABLE public.journal_pilotage ADD CONSTRAINT ck_journal_pilotage_action CHECK (action IN
    ('CREATION', 'MODIFICATION', 'DESACTIVATION', 'SOUMISSION', 'VALIDATION', 'REJET', 'AUTO_VALIDATION', 'RECTIFICATION'));
