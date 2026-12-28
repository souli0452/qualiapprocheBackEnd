--
-- evaluation-service — le plan d'audit retient les comptes des personnes, et plus seulement leur nom.
--
-- Le contrôle « nul ne s'audite soi-même » comparait des noms saisis : deux homonymes étaient pris
-- pour une même personne. Facultatif : une personne sans compte reste désignée par son nom.
--
ALTER TABLE public.activite_plan ADD COLUMN auditeur_ids text;
ALTER TABLE public.activite_plan ADD COLUMN personnes_auditees_ids text;
