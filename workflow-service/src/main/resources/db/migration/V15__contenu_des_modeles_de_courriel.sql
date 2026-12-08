-- Le contenu d'un modèle de courriel, rédigé depuis l'écran d'administration — titre, paragraphes,
-- encadré, bouton — et mis en page dans le gabarit maître QualiSira à l'envoi. Stocké en JSON.
--
-- Le corps HTML devient facultatif : il ne sert plus qu'aux modèles sans contenu (mode avancé, et
-- modèles retouchés à la main avant cette version, qui partent tels qu'ils ont été écrits).
ALTER TABLE public.workflow_email_template ADD COLUMN contenu text;
ALTER TABLE public.workflow_email_template ALTER COLUMN body DROP NOT NULL;
