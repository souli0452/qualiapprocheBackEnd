--
-- planification-service — V4 : le calcul de la performance (M15, phase 3).
--
-- evaluation_indicateur : le calcul d'un indicateur pour une période qui porte un résultat validé —
-- statut, écart, taux d'atteinte, tendance, et les compteurs que liront les alertes (périodes
-- consécutives au-delà du seuil critique, dégradations consécutives). Une période sans résultat
-- validé n'a pas de ligne : elle est « non renseignée ».
--
-- evaluation_objectif et instantane_performance : l'état des objectifs et l'indice du processus
-- pour chaque fenêtre de suivi de l'exercice (mois, trimestre, semestre, exercice), photographiés
-- à chaque calcul. Ils gardent l'historique de l'indice ; le tableau de bord, lui, recalcule à la
-- lecture à partir des évaluations d'indicateurs, pour suivre aussitôt un changement de points.
--
-- Le statut est gardé par son code (ATTEINT, VIGILANCE, NON_ATTEINT, NON_RENSEIGNE) : ce sont des
-- valeurs système, dont seuls le libellé, la couleur et les points changent.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

CREATE TABLE public.evaluation_indicateur (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    indicateur_id uuid NOT NULL,
    periode_mesure_id uuid NOT NULL,
    structure_id uuid NOT NULL,
    date_debut date NOT NULL,
    date_fin date NOT NULL,
    statut character varying(30) NOT NULL,
    valeur numeric(12,4) NOT NULL,
    ecart numeric(12,4) NOT NULL,
    taux_atteinte numeric(5,1) NOT NULL,
    tendance character varying(10),
    periodes_sous_seuil integer NOT NULL,
    degradations_consecutives integer NOT NULL,
    calcule_le timestamp(6) without time zone NOT NULL,

    CONSTRAINT pk_evaluation_indicateur PRIMARY KEY (id),
    CONSTRAINT uk_evaluation_indicateur_periode UNIQUE (indicateur_id, periode_mesure_id),
    CONSTRAINT fk_evaluation_indicateur_indicateur FOREIGN KEY (indicateur_id) REFERENCES public.indicateur (id),
    CONSTRAINT fk_evaluation_indicateur_periode FOREIGN KEY (periode_mesure_id) REFERENCES public.periode_mesure (id),
    CONSTRAINT ck_evaluation_indicateur_tendance CHECK (tendance IS NULL OR tendance IN ('HAUSSE', 'BAISSE', 'STABLE'))
);

CREATE INDEX idx_evaluation_indicateur_processus ON public.evaluation_indicateur (structure_id, date_fin);

CREATE TABLE public.evaluation_objectif (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    objectif_id uuid NOT NULL,
    date_debut date NOT NULL,
    date_fin date NOT NULL,
    statut character varying(30) NOT NULL,
    score numeric(5,1),
    nb_indicateurs_mesures integer NOT NULL,
    mesure_partielle boolean NOT NULL,
    calcule_le timestamp(6) without time zone NOT NULL,

    CONSTRAINT pk_evaluation_objectif PRIMARY KEY (id),
    CONSTRAINT uk_evaluation_objectif_fenetre UNIQUE (objectif_id, date_debut, date_fin),
    CONSTRAINT fk_evaluation_objectif_objectif FOREIGN KEY (objectif_id) REFERENCES public.objectif (id)
);

CREATE TABLE public.instantane_performance (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    structure_id uuid NOT NULL,
    exercice_id uuid NOT NULL,
    date_debut date NOT NULL,
    date_fin date NOT NULL,
    indice numeric(5,1),
    couverture_pct numeric(5,1) NOT NULL,
    nb_objectifs integer NOT NULL,
    nb_objectifs_atteints integer NOT NULL,
    nb_indicateurs integer NOT NULL,
    nb_indicateurs_atteints integer NOT NULL,
    nb_mesures_en_retard integer NOT NULL,
    calcule_le timestamp(6) without time zone NOT NULL,

    CONSTRAINT pk_instantane_performance PRIMARY KEY (id),
    CONSTRAINT uk_instantane_performance_fenetre UNIQUE (structure_id, date_debut, date_fin),
    CONSTRAINT fk_instantane_performance_exercice FOREIGN KEY (exercice_id) REFERENCES public.exercice (id)
);

CREATE INDEX idx_instantane_performance_exercice ON public.instantane_performance (exercice_id, date_fin);
