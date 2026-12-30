--
-- planification-service — V23 : le cycle de vie du périmètre d'analyse.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--
-- Complément au diagramme de classes (règles PA-03 et PA-04) : référence attribuée par
-- le système, statut En préparation → Actif → Clos. L'interrupteur actif est remplacé
-- par ce statut ; les lignes déjà créées repartent « En préparation » avec une
-- référence provisoire, à réattribuer si nécessaire avant mise en production.

ALTER TABLE public.perimetre_analyse
    ADD COLUMN reference character varying(20) NOT NULL DEFAULT 'PER-0000-000',
    ADD COLUMN statut character varying(20) NOT NULL DEFAULT 'EN_PREPARATION';

ALTER TABLE public.perimetre_analyse DROP COLUMN actif;
