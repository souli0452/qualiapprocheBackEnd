--
-- planification-service — V11 : le verrouillage optimiste des objets du pilotage.
--
-- Le résultat de mesure porte déjà sa version (V3). Les autres objets que plusieurs personnes,
-- ou une personne et une ronde, modifient en même temps la reçoivent à leur tour : alertes,
-- habilitations, indicateurs, objectifs, exercices. La seconde de deux modifications simultanées
-- est refusée (409) au lieu d'écraser la première sans rien dire.
--
-- Rien n'est retiré : les lignes existantes partent de la version 0.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

ALTER TABLE public.alerte_pilotage ADD COLUMN version bigint DEFAULT 0 NOT NULL;
ALTER TABLE public.habilitation_processus ADD COLUMN version bigint DEFAULT 0 NOT NULL;
ALTER TABLE public.indicateur ADD COLUMN version bigint DEFAULT 0 NOT NULL;
ALTER TABLE public.objectif ADD COLUMN version bigint DEFAULT 0 NOT NULL;
ALTER TABLE public.exercice ADD COLUMN version bigint DEFAULT 0 NOT NULL;
