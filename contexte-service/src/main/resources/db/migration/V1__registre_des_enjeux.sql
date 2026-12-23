--
-- contexte-service — V1 : le registre des enjeux internes et externes (ISO 9001 §4.1).
--
-- Paramétrage, enjeux, évaluations de pertinence, analyses SWOT et PESTEL. Les autres services n'y
-- sont que des identifiants accompagnés de leur libellé recopié : aucune clé étrangère vers eux.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

-- ------------------------------------------------------------------ socle du service

CREATE TABLE IF NOT EXISTS public.shedlock (
    name       varchar(64)  NOT NULL,
    lock_until timestamp    NOT NULL,
    locked_at  timestamp    NOT NULL,
    locked_by  varchar(255) NOT NULL,
    CONSTRAINT shedlock_pkey PRIMARY KEY (name)
);

CREATE TABLE public.message_sortant (
    id                     uuid         NOT NULL,
    destination            varchar(200) NOT NULL,
    type                   varchar(64)  NOT NULL,
    contenu                text         NOT NULL,
    statut                 varchar(16)  NOT NULL,
    tentatives             integer      NOT NULL DEFAULT 0,
    prochaine_tentative_at timestamp    NOT NULL,
    derniere_erreur        text,
    cree_le                timestamp    NOT NULL,
    publie_le              timestamp,
    CONSTRAINT message_sortant_pkey PRIMARY KEY (id),
    CONSTRAINT ck_message_sortant_statut CHECK (statut IN ('A_PUBLIER', 'EN_COURS', 'PUBLIE'))
);
CREATE INDEX idx_message_sortant_echeance ON public.message_sortant (statut, prochaine_tentative_at);

CREATE TABLE public.message_traite (
    id      uuid      NOT NULL,
    recu_le timestamp NOT NULL,
    CONSTRAINT message_traite_pkey PRIMARY KEY (id)
);

CREATE TABLE public.serie_numero (
    cle_serie       varchar(128) NOT NULL,
    valeur_courante bigint       NOT NULL,
    CONSTRAINT serie_numero_pkey PRIMARY KEY (cle_serie),
    CONSTRAINT ck_serie_numero_positive CHECK (valeur_courante >= 0)
);

-- Le journal du module : une ligne par création, champ modifié ou décision ; jamais réécrit.
CREATE TABLE public.enj_journal (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    entite_type character varying(50) NOT NULL,
    entite_id uuid NOT NULL,
    entite_code character varying(30),
    action character varying(20) NOT NULL,
    champ character varying(50),
    ancienne_valeur text,
    nouvelle_valeur text,

    CONSTRAINT pk_enj_journal PRIMARY KEY (id)
);
CREATE INDEX idx_enj_journal_entite ON public.enj_journal (direction_id, entite_id, created_at DESC);

-- ------------------------------------------------------------------ paramétrage, propre à chaque direction

CREATE TABLE public.enj_configuration (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    methode_defaut character varying(20) NOT NULL,
    frequence_haute integer NOT NULL,
    frequence_moyenne integer NOT NULL,
    frequence_basse integer NOT NULL,
    frequence_non_pertinent integer NOT NULL,
    arbitrage_haute boolean NOT NULL,
    arbitrage_confidentiel boolean NOT NULL,
    arbitrage_climat boolean NOT NULL,
    seuil_budget_arbitrage numeric(15,2) NOT NULL,
    version bigint DEFAULT 0 NOT NULL,

    CONSTRAINT pk_enj_configuration PRIMARY KEY (id),
    CONSTRAINT uk_enj_configuration_direction UNIQUE (direction_id),
    CONSTRAINT ck_enj_configuration_methode CHECK (methode_defaut IN ('QUALITATIVE', 'PONDEREE'))
);

CREATE TABLE public.enj_categorie (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    code character varying(20) NOT NULL,
    libelle character varying(100) NOT NULL,
    type_applicable character varying(10) NOT NULL,
    parent_id uuid,
    actif boolean DEFAULT true NOT NULL,
    ordre integer DEFAULT 0 NOT NULL,

    CONSTRAINT pk_enj_categorie PRIMARY KEY (id),
    CONSTRAINT uk_enj_categorie_code UNIQUE (direction_id, code),
    CONSTRAINT fk_enj_categorie_parent FOREIGN KEY (parent_id) REFERENCES public.enj_categorie (id),
    CONSTRAINT ck_enj_categorie_type CHECK (type_applicable IN ('INTERNE', 'EXTERNE', 'LES_DEUX'))
);

-- Orientations stratégiques et résultats attendus du SMQ : même forme, même usage (RG-ENJ-021).
CREATE TABLE public.enj_repere (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    nature character varying(20) NOT NULL,
    code character varying(20) NOT NULL,
    libelle character varying(255) NOT NULL,
    horizon character varying(50),
    actif boolean DEFAULT true NOT NULL,
    ordre integer DEFAULT 0 NOT NULL,

    CONSTRAINT pk_enj_repere PRIMARY KEY (id),
    CONSTRAINT uk_enj_repere_code UNIQUE (direction_id, nature, code),
    CONSTRAINT ck_enj_repere_nature CHECK (nature IN ('ORIENTATION', 'RESULTAT_ATTENDU'))
);

-- La cotation pondérée, versionnée : une modification crée une version, les évaluations gardent la leur.
CREATE TABLE public.enj_methode_evaluation (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    numero integer NOT NULL,
    seuil_pertinent numeric(5,2) NOT NULL,
    seuil_a_examiner numeric(5,2) NOT NULL,
    seuil_priorite_haute numeric(5,2) NOT NULL,
    active boolean NOT NULL,

    CONSTRAINT pk_enj_methode_evaluation PRIMARY KEY (id),
    CONSTRAINT uk_enj_methode_evaluation_numero UNIQUE (direction_id, numero),
    CONSTRAINT ck_enj_methode_evaluation_seuils CHECK (seuil_a_examiner < seuil_pertinent
        AND seuil_pertinent <= seuil_priorite_haute AND seuil_a_examiner >= 0 AND seuil_priorite_haute <= 100)
);
CREATE UNIQUE INDEX uk_enj_methode_evaluation_active ON public.enj_methode_evaluation (direction_id) WHERE active;

CREATE TABLE public.enj_critere (
    methode_id uuid NOT NULL,
    ordre integer NOT NULL,
    code character varying(20) NOT NULL,
    libelle character varying(150) NOT NULL,
    poids integer NOT NULL,
    aide text,

    CONSTRAINT pk_enj_critere PRIMARY KEY (methode_id, ordre),
    CONSTRAINT fk_enj_critere_methode FOREIGN KEY (methode_id) REFERENCES public.enj_methode_evaluation (id),
    CONSTRAINT ck_enj_critere_poids CHECK (poids BETWEEN 0 AND 100)
);

-- ------------------------------------------------------------------ registre

CREATE TABLE public.enj_enjeu (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    reference character varying(20) NOT NULL,
    intitule character varying(200) NOT NULL,
    description text,
    type character varying(10) NOT NULL,
    categorie_id uuid,
    sous_categorie_id uuid,
    sens character varying(15),
    methode_identification character varying(15) NOT NULL,
    origine character varying(30),
    origine_precision character varying(255),
    date_identification date NOT NULL,
    horizon character varying(10),
    tendance character varying(15),
    lie_climat boolean,
    lie_climat_explication text,
    confidentiel boolean DEFAULT false NOT NULL,
    influence text,
    niveau_pertinence character varying(15),
    score numeric(5,2),
    justification text,
    priorite character varying(10),
    responsable_id character varying(255),
    responsable_nom character varying(255),
    surveillant_id character varying(255),
    surveillant_nom character varying(255),
    modalites_surveillance text,
    frequence_mois integer,
    date_derniere_revue date,
    date_prochaine_revue date,
    statut character varying(25) NOT NULL,
    archive boolean DEFAULT false NOT NULL,
    motif_archivage text,
    faits character varying(500),
    version bigint DEFAULT 0 NOT NULL,

    CONSTRAINT pk_enj_enjeu PRIMARY KEY (id),
    CONSTRAINT uk_enj_enjeu_reference UNIQUE (direction_id, reference),
    CONSTRAINT fk_enj_enjeu_categorie FOREIGN KEY (categorie_id) REFERENCES public.enj_categorie (id),
    CONSTRAINT fk_enj_enjeu_sous_categorie FOREIGN KEY (sous_categorie_id) REFERENCES public.enj_categorie (id),
    CONSTRAINT ck_enj_enjeu_type CHECK (type IN ('INTERNE', 'EXTERNE')),
    CONSTRAINT ck_enj_enjeu_statut CHECK (statut IN ('BROUILLON', 'EN_EVALUATION', 'A_VALIDER', 'EN_TRAITEMENT',
        'A_EVALUER_EFFICACITE', 'PERTINENT', 'NON_PERTINENT', 'A_REEXAMINER', 'REJETE')),
    CONSTRAINT ck_enj_enjeu_pertinence CHECK (niveau_pertinence IS NULL OR justification IS NOT NULL),
    CONSTRAINT ck_enj_enjeu_archive CHECK (NOT archive OR motif_archivage IS NOT NULL),
    CONSTRAINT ck_enj_enjeu_frequence CHECK (frequence_mois IS NULL OR frequence_mois IN (1, 3, 6, 12, 24))
);
CREATE INDEX idx_enj_enjeu_registre ON public.enj_enjeu (direction_id, statut, archive);
CREATE INDEX idx_enj_enjeu_echeance ON public.enj_enjeu (direction_id, date_prochaine_revue);

CREATE TABLE public.enj_enjeu_entite (
    enjeu_id uuid NOT NULL,
    structure_id uuid NOT NULL,
    code character varying(255),
    libelle character varying(255),
    CONSTRAINT pk_enj_enjeu_entite PRIMARY KEY (enjeu_id, structure_id),
    CONSTRAINT fk_enj_enjeu_entite FOREIGN KEY (enjeu_id) REFERENCES public.enj_enjeu (id)
);

CREATE TABLE public.enj_enjeu_processus (
    enjeu_id uuid NOT NULL,
    structure_id uuid NOT NULL,
    code character varying(255),
    libelle character varying(255),
    CONSTRAINT pk_enj_enjeu_processus PRIMARY KEY (enjeu_id, structure_id),
    CONSTRAINT fk_enj_enjeu_processus FOREIGN KEY (enjeu_id) REFERENCES public.enj_enjeu (id)
);
CREATE INDEX idx_enj_enjeu_processus_structure ON public.enj_enjeu_processus (structure_id);

CREATE TABLE public.enj_enjeu_repere (
    enjeu_id uuid NOT NULL,
    repere_id uuid NOT NULL,
    CONSTRAINT pk_enj_enjeu_repere PRIMARY KEY (enjeu_id, repere_id),
    CONSTRAINT fk_enj_enjeu_repere_enjeu FOREIGN KEY (enjeu_id) REFERENCES public.enj_enjeu (id),
    CONSTRAINT fk_enj_enjeu_repere_repere FOREIGN KEY (repere_id) REFERENCES public.enj_repere (id)
);

-- ------------------------------------------------------------------ évaluations de pertinence, jamais réécrites

CREATE TABLE public.enj_evaluation (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    enjeu_id uuid NOT NULL,
    methode character varying(20) NOT NULL,
    version_methode integer,
    score numeric(5,2),
    resultat_propose character varying(15),
    decision character varying(15) NOT NULL,
    justification text NOT NULL,
    motif_ecart text,
    priorite_proposee character varying(10),
    priorite character varying(10),
    motif_priorite text,

    CONSTRAINT pk_enj_evaluation PRIMARY KEY (id),
    CONSTRAINT fk_enj_evaluation_enjeu FOREIGN KEY (enjeu_id) REFERENCES public.enj_enjeu (id),
    CONSTRAINT ck_enj_evaluation_decision CHECK (decision IN ('PERTINENT', 'NON_PERTINENT'))
);
CREATE INDEX idx_enj_evaluation_enjeu ON public.enj_evaluation (enjeu_id, created_at DESC);

CREATE TABLE public.enj_note_critere (
    evaluation_id uuid NOT NULL,
    ordre integer NOT NULL,
    code character varying(20) NOT NULL,
    libelle character varying(150) NOT NULL,
    poids integer NOT NULL,
    note integer NOT NULL,
    CONSTRAINT pk_enj_note_critere PRIMARY KEY (evaluation_id, ordre),
    CONSTRAINT fk_enj_note_critere_evaluation FOREIGN KEY (evaluation_id) REFERENCES public.enj_evaluation (id),
    CONSTRAINT ck_enj_note_critere_note CHECK (note BETWEEN 0 AND 4)
);

-- ------------------------------------------------------------------ analyses SWOT et PESTEL

CREATE TABLE public.enj_analyse (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    reference character varying(20) NOT NULL,
    methode character varying(10) NOT NULL,
    titre character varying(200) NOT NULL,
    perimetre text,
    date_analyse date NOT NULL,
    participants text,
    statut character varying(10) NOT NULL,
    version bigint DEFAULT 0 NOT NULL,

    CONSTRAINT pk_enj_analyse PRIMARY KEY (id),
    CONSTRAINT uk_enj_analyse_reference UNIQUE (direction_id, reference),
    CONSTRAINT ck_enj_analyse_methode CHECK (methode IN ('SWOT', 'PESTEL')),
    CONSTRAINT ck_enj_analyse_statut CHECK (statut IN ('BROUILLON', 'EN_COURS', 'FINALISEE'))
);

CREATE TABLE public.enj_facteur (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    analyse_id uuid NOT NULL,
    dimension character varying(20) NOT NULL,
    code character varying(10) NOT NULL,
    libelle character varying(200) NOT NULL,
    description text,
    sens character varying(15),
    horizon character varying(10),
    niveau integer,
    enjeu_id uuid,

    CONSTRAINT pk_enj_facteur PRIMARY KEY (id),
    CONSTRAINT uk_enj_facteur_code UNIQUE (analyse_id, code),
    CONSTRAINT fk_enj_facteur_analyse FOREIGN KEY (analyse_id) REFERENCES public.enj_analyse (id),
    CONSTRAINT fk_enj_facteur_enjeu FOREIGN KEY (enjeu_id) REFERENCES public.enj_enjeu (id),
    CONSTRAINT ck_enj_facteur_niveau CHECK (niveau IS NULL OR niveau BETWEEN 1 AND 3)
);
CREATE INDEX idx_enj_facteur_enjeu ON public.enj_facteur (enjeu_id);

-- ------------------------------------------------------------------ traitement : plan, actions, efficacité

CREATE TABLE public.enj_plan_traitement (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    enjeu_id uuid NOT NULL,
    strategie character varying(15) NOT NULL,
    justification_strategie text,
    objectif character varying(500),
    critere_efficacite character varying(500),
    valeur_cible numeric(15,2),
    unite character varying(30),
    date_evaluation_prevue date,
    nb_boucles integer DEFAULT 0 NOT NULL,
    evaluation_soumise boolean DEFAULT false NOT NULL,
    version bigint DEFAULT 0 NOT NULL,

    CONSTRAINT pk_enj_plan_traitement PRIMARY KEY (id),
    CONSTRAINT uk_enj_plan_traitement_enjeu UNIQUE (enjeu_id),
    CONSTRAINT fk_enj_plan_traitement_enjeu FOREIGN KEY (enjeu_id) REFERENCES public.enj_enjeu (id),
    CONSTRAINT ck_enj_plan_traitement_strategie CHECK (strategie IN ('EXPLOITER', 'RENFORCER', 'ATTENUER', 'S_ADAPTER', 'SURVEILLER'))
);

-- Les colonnes de numero à statut viennent des classes communes AbstractPlanAction et
-- AbstractActionDeTraitement ; le reste est propre aux enjeux (ISO 9001 §6.2.2).
CREATE TABLE public.enj_action (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    numero character varying(20),
    responsable_id uuid,
    responsable_nom character varying(255),
    date_echeance date,
    date_realisation date,
    critere_efficacite text,
    constat_efficacite text,
    workflow_id uuid,
    verrou_version bigint DEFAULT 0 NOT NULL,
    intitule character varying(200) NOT NULL,
    description text,
    processus_id uuid,
    processus_libelle character varying(255),
    statut character varying(25) NOT NULL,

    enjeu_id uuid NOT NULL,
    boucle integer DEFAULT 0 NOT NULL,
    type_action character varying(25),
    priorite character varying(10),
    contributeurs character varying(500),
    designe_par_nom character varying(255),
    date_debut_prevue date,
    nb_reports integer DEFAULT 0 NOT NULL,
    avancement integer DEFAULT 0 NOT NULL,
    ressources_humaines text,
    ressources_materielles text,
    ressources_externes text,
    budget_estime numeric(15,2),
    budget_consomme numeric(15,2),
    valeur_cible character varying(100),
    methode_verification character varying(20),
    date_verification_prevue date,
    moyens_surveillance text,
    frequence_suivi character varying(15),
    motif_annulation text,
    engagee_le date,
    dernier_rappel date,
    derniere_relance date,

    CONSTRAINT pk_enj_action PRIMARY KEY (id),
    CONSTRAINT uk_enj_action_numero UNIQUE (direction_id, numero),
    CONSTRAINT fk_enj_action_enjeu FOREIGN KEY (enjeu_id) REFERENCES public.enj_enjeu (id),
    CONSTRAINT ck_enj_action_statut CHECK (statut IN ('BROUILLON', 'A_REALISER', 'A_REAFFECTER', 'REALISATION_A_VERIFIER',
        'EFFICACITE_A_MESURER', 'SOLDEE', 'ANNULEE')),
    CONSTRAINT ck_enj_action_dates CHECK (date_debut_prevue IS NULL OR date_echeance IS NULL OR date_debut_prevue <= date_echeance),
    CONSTRAINT ck_enj_action_avancement CHECK (avancement BETWEEN 0 AND 100),
    CONSTRAINT ck_enj_action_reports CHECK (nb_reports BETWEEN 0 AND 2),
    CONSTRAINT ck_enj_action_annulation CHECK (statut <> 'ANNULEE' OR motif_annulation IS NOT NULL)
);
CREATE INDEX idx_enj_action_enjeu ON public.enj_action (enjeu_id);
CREATE INDEX idx_enj_action_echeance ON public.enj_action (statut, date_echeance);

CREATE TABLE public.enj_evaluation_efficacite (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    enjeu_id uuid NOT NULL,
    boucle integer NOT NULL,
    resultat character varying(25) NOT NULL,
    valeur_mesuree character varying(100) NOT NULL,
    constat text NOT NULL,

    CONSTRAINT pk_enj_evaluation_efficacite PRIMARY KEY (id),
    CONSTRAINT fk_enj_evaluation_efficacite_enjeu FOREIGN KEY (enjeu_id) REFERENCES public.enj_enjeu (id),
    CONSTRAINT ck_enj_evaluation_efficacite_resultat CHECK (resultat IN ('EFFICACE', 'PARTIELLEMENT_EFFICACE', 'NON_EFFICACE'))
);
CREATE INDEX idx_enj_evaluation_efficacite ON public.enj_evaluation_efficacite (enjeu_id, created_at DESC);

CREATE TABLE public.enj_piece_jointe (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    ressource_id uuid NOT NULL,
    nom character varying(255) NOT NULL,
    ext character varying(20),
    type character varying(150),
    url character varying(500) NOT NULL,

    CONSTRAINT pk_enj_piece_jointe PRIMARY KEY (id)
);
CREATE INDEX idx_enj_piece_jointe_ressource ON public.enj_piece_jointe (ressource_id);
