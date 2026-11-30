--
-- planification-service — V1 : le paramétrage du pilotage par processus (M15).
--
-- Les listes de choix du module, propres à chaque direction et codifiées (ParametreBase de
-- common) : une valeur « système » est lue par les calculs, elle garde son code et ne se retire
-- pas. Les valeurs de départ sont livrées à la première lecture d'une direction
-- (ValeursLivrees), et non ici : la direction n'est connue qu'avec l'utilisateur.
--
-- S'y ajoutent les exercices et les réglages généraux (un enregistrement par direction).
--
-- Les énumérations du modèle (sens de performance, fréquence, origine des données, formats et
-- modèles d'export) ne sont pas des tables : le code en dépend, l'utilisateur ne les administre pas.
-- Les pilotes et copilotes ne sont pas des tables non plus : ce sont les porteurs des rôles
-- PILOTE et COPILOTE dans la structure du processus (Keycloak, lus par user-service).
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

-- Verrous des traitements planifiés entre instances (VerrouDesTachesConfig de common).
CREATE TABLE IF NOT EXISTS public.shedlock (
    name       varchar(64)  NOT NULL,
    lock_until timestamp    NOT NULL,
    locked_at  timestamp    NOT NULL,
    locked_by  varchar(255) NOT NULL,
    CONSTRAINT shedlock_pkey PRIMARY KEY (name)
);

-- Liste « Type » du formulaire objectif.
CREATE TABLE public.type_objectif (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    code character varying(30) NOT NULL,
    libelle character varying(150) NOT NULL,
    description text,
    ordre integer NOT NULL,
    actif boolean DEFAULT true NOT NULL,
    systeme boolean DEFAULT false NOT NULL,

    CONSTRAINT pk_type_objectif PRIMARY KEY (id),
    CONSTRAINT uk_type_objectif_code UNIQUE (direction_id, code)
);

CREATE INDEX idx_type_objectif_direction ON public.type_objectif (direction_id);

-- Liste « Unité » du formulaire indicateur ; les bornes contrôlent la saisie d'un résultat.
CREATE TABLE public.unite_mesure (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    code character varying(30) NOT NULL,
    libelle character varying(150) NOT NULL,
    description text,
    ordre integer NOT NULL,
    actif boolean DEFAULT true NOT NULL,
    systeme boolean DEFAULT false NOT NULL,
    symbole character varying(10) NOT NULL,
    nb_decimales integer NOT NULL,
    valeur_min numeric(12,4),
    valeur_max numeric(12,4),

    CONSTRAINT pk_unite_mesure PRIMARY KEY (id),
    CONSTRAINT uk_unite_mesure_code UNIQUE (direction_id, code)
);

CREATE INDEX idx_unite_mesure_direction ON public.unite_mesure (direction_id);

-- Statuts d'un indicateur ou d'un objectif, et les points qu'ils valent dans l'indice.
CREATE TABLE public.niveau_qualification (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    code character varying(30) NOT NULL,
    libelle character varying(150) NOT NULL,
    description text,
    ordre integer NOT NULL,
    actif boolean DEFAULT true NOT NULL,
    systeme boolean DEFAULT false NOT NULL,
    couleur character varying(7) NOT NULL,
    points integer NOT NULL,
    inclus_dans_indice boolean NOT NULL,
    rang_gravite integer NOT NULL,

    CONSTRAINT pk_niveau_qualification PRIMARY KEY (id),
    CONSTRAINT uk_niveau_qualification_code UNIQUE (direction_id, code)
);

CREATE INDEX idx_niveau_qualification_direction ON public.niveau_qualification (direction_id);

-- Niveaux de gravité des alertes, et leurs canaux de notification.
CREATE TABLE public.niveau_alerte (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    code character varying(30) NOT NULL,
    libelle character varying(150) NOT NULL,
    description text,
    ordre integer NOT NULL,
    actif boolean DEFAULT true NOT NULL,
    systeme boolean DEFAULT false NOT NULL,
    couleur character varying(7) NOT NULL,
    rang integer NOT NULL,
    notifier_cloche boolean NOT NULL,
    notifier_email boolean NOT NULL,

    CONSTRAINT pk_niveau_alerte PRIMARY KEY (id),
    CONSTRAINT uk_niveau_alerte_code UNIQUE (direction_id, code)
);

CREATE INDEX idx_niveau_alerte_direction ON public.niveau_alerte (direction_id);

-- Règles d'alerte AL-01 à AL-09 : seuil de déclenchement et niveau attribué.
CREATE TABLE public.type_alerte (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    code character varying(30) NOT NULL,
    libelle character varying(150) NOT NULL,
    description text,
    ordre integer NOT NULL,
    actif boolean DEFAULT true NOT NULL,
    systeme boolean DEFAULT false NOT NULL,
    niveau_alerte_id uuid NOT NULL,
    seuil integer NOT NULL,
    unite_seuil character varying(10) NOT NULL,
    action_recommandee character varying(150),

    CONSTRAINT pk_type_alerte PRIMARY KEY (id),
    CONSTRAINT uk_type_alerte_code UNIQUE (direction_id, code),
    CONSTRAINT fk_type_alerte_niveau FOREIGN KEY (niveau_alerte_id) REFERENCES public.niveau_alerte (id),
    CONSTRAINT ck_type_alerte_unite CHECK (unite_seuil IN ('PERIODES', 'JOURS'))
);

CREATE INDEX idx_type_alerte_direction ON public.type_alerte (direction_id);

-- Exercices de pilotage : un par année et par direction ; clôturé, il n'accepte plus de saisie.
CREATE TABLE public.exercice (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    annee integer NOT NULL,
    libelle character varying(50) NOT NULL,
    date_debut date NOT NULL,
    date_fin date NOT NULL,
    statut character varying(10) NOT NULL,

    CONSTRAINT pk_exercice PRIMARY KEY (id),
    CONSTRAINT uk_exercice_annee UNIQUE (direction_id, annee),
    CONSTRAINT ck_exercice_statut CHECK (statut IN ('OUVERT', 'CLOTURE')),
    CONSTRAINT ck_exercice_dates CHECK (date_debut < date_fin)
);

CREATE INDEX idx_exercice_direction ON public.exercice (direction_id);

-- Réglages généraux du calcul et des alertes : un seul enregistrement par direction.
CREATE TABLE public.reglages_pilotage (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    seuil_indice_vert integer NOT NULL,
    seuil_indice_orange integer NOT NULL,
    couverture_minimale_pct integer NOT NULL,
    delai_saisie_defaut_jours integer NOT NULL,
    seuil_tendance_pct numeric(5,2) NOT NULL,
    nb_alertes_max integer NOT NULL,

    CONSTRAINT pk_reglages_pilotage PRIMARY KEY (id),
    CONSTRAINT uk_reglages_pilotage_direction UNIQUE (direction_id),
    CONSTRAINT ck_reglages_pilotage_seuils CHECK (seuil_indice_vert > seuil_indice_orange)
);
