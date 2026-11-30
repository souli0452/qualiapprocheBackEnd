--
-- planification-service — V8 : les habilitations aux processus (M15, UC-20).
--
-- Qui pilote quel processus, et qui le copilote. Remplace la règle de V1 (« les porteurs des
-- rôles PILOTE et COPILOTE dans la structure du processus »), qui ne permettait ni de piloter
-- plusieurs processus, ni un processus hors de sa structure, ni de dire qui pilotait à une date.
--
-- Une habilitation ne se supprime pas : elle se clôt (date_fin, motif_fin). Elle vaut du jour de
-- sa date de début inclus au jour de sa date de fin exclu ; sans date de fin, elle est en cours.
-- Les invariants tiennent dans la base, et non dans le seul code : deux nominations simultanées
-- ne peuvent pas laisser deux pilotes en cours sur un même processus.
--
-- Table seulement ajoutée : aucune table existante n'est modifiée.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

CREATE TABLE public.habilitation_processus (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    utilisateur_id character varying(255) NOT NULL,
    utilisateur_nom character varying(255),
    utilisateur_email character varying(255),
    structure_id uuid NOT NULL,
    structure_libelle character varying(255),
    role character varying(10) NOT NULL,
    date_debut date NOT NULL,
    date_fin date,
    motif_fin character varying(15),

    CONSTRAINT pk_habilitation_processus PRIMARY KEY (id),
    CONSTRAINT ck_habilitation_processus_role CHECK (role IN ('PILOTE', 'COPILOTE')),
    CONSTRAINT ck_habilitation_processus_motif CHECK (motif_fin IS NULL OR motif_fin IN ('REMPLACEMENT', 'DEPART', 'ERREUR', 'AUTRE')),
    CONSTRAINT ck_habilitation_processus_dates CHECK (date_fin IS NULL OR date_fin >= date_debut),
    CONSTRAINT ck_habilitation_processus_cloture CHECK ((date_fin IS NULL) = (motif_fin IS NULL))
);

-- Un seul pilote en cours par processus.
CREATE UNIQUE INDEX ux_habilitation_pilote_en_cours
    ON public.habilitation_processus (structure_id)
    WHERE role = 'PILOTE' AND date_fin IS NULL;

-- Une personne n'a qu'une habilitation en cours sur un processus : pilote ou copilote, pas les deux.
CREATE UNIQUE INDEX ux_habilitation_personne_en_cours
    ON public.habilitation_processus (structure_id, utilisateur_id)
    WHERE date_fin IS NULL;

-- Les lectures : les habilitations d'une personne (à chaque requête), l'équipe d'un processus.
CREATE INDEX idx_habilitation_utilisateur ON public.habilitation_processus (direction_id, utilisateur_id);
CREATE INDEX idx_habilitation_processus ON public.habilitation_processus (structure_id, date_debut DESC);
