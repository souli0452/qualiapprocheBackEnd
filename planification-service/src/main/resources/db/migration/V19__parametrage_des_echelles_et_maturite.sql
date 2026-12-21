--
-- planification-service — V19 : le paramétrage complet du module Risques (UC-01 à UC-04).
--
-- Niveau de maturité et fonctionnalités, échelles de tailles différentes avec leurs libellés,
-- règle de calcul (P × G, P × G × (1 − maîtrise), P + G, matrice personnalisée), niveaux de
-- maîtrise, décision attendue par niveau, méthodes d'analyse actives.
--
-- La fiche garde désormais la probabilité, la gravité et la maîtrise de ses trois cotations, pour
-- les projeter quand l'échelle change ; chaque cotation de l'historique garde le paramétrage qui
-- l'a classée (échelles, règle, version).
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

-- Réglages : deux échelles au lieu d'une, règle de calcul, maturité, appétence de la matrice.
ALTER TABLE public.reglages_risques DROP CONSTRAINT ck_reglages_risques_echelle;
ALTER TABLE public.reglages_risques DROP CONSTRAINT ck_reglages_risques_seuils;
ALTER TABLE public.reglages_risques DROP CONSTRAINT ck_reglages_risques_appetence;
ALTER TABLE public.reglages_risques RENAME COLUMN echelle TO echelle_probabilite;
ALTER TABLE public.reglages_risques ADD COLUMN echelle_gravite integer;
UPDATE public.reglages_risques SET echelle_gravite = echelle_probabilite;
ALTER TABLE public.reglages_risques ALTER COLUMN echelle_gravite SET NOT NULL;
ALTER TABLE public.reglages_risques ADD COLUMN niveau_maturite integer DEFAULT 3 NOT NULL;
ALTER TABLE public.reglages_risques ADD COLUMN regle_calcul character varying(25) DEFAULT 'PRODUIT' NOT NULL;
ALTER TABLE public.reglages_risques ADD COLUMN niveau_appetence character varying(10) DEFAULT 'MODERE' NOT NULL;

ALTER TABLE public.reglages_risques ADD CONSTRAINT ck_reglages_risques_echelles
    CHECK (echelle_probabilite IN (3, 4, 5, 6, 10) AND echelle_gravite IN (3, 4, 5, 6, 10));
-- Le score le plus haut dépend de la règle : la borne haute des seuils est contrôlée par le service.
ALTER TABLE public.reglages_risques ADD CONSTRAINT ck_reglages_risques_seuils
    CHECK (1 < seuil_modere AND seuil_modere < seuil_eleve AND seuil_eleve < seuil_critique);
ALTER TABLE public.reglages_risques ADD CONSTRAINT ck_reglages_risques_appetence CHECK (seuil_appetence >= 1);
ALTER TABLE public.reglages_risques ADD CONSTRAINT ck_reglages_risques_maturite CHECK (niveau_maturite BETWEEN 1 AND 5);
ALTER TABLE public.reglages_risques ADD CONSTRAINT ck_reglages_risques_regle
    CHECK (regle_calcul IN ('PRODUIT', 'PRODUIT_MAITRISE', 'SOMME', 'MATRICE_PERSONNALISEE'));
ALTER TABLE public.reglages_risques ADD CONSTRAINT ck_reglages_risques_niveau_appetence
    CHECK (niveau_appetence IN ('FAIBLE', 'MODERE', 'ELEVE', 'CRITIQUE'));

-- Libellés et définitions des niveaux de chaque axe.
CREATE TABLE public.reglages_risques_echelle (
    reglages_id uuid NOT NULL,
    axe character varying(15) NOT NULL,
    rang integer NOT NULL,
    libelle character varying(100) NOT NULL,
    description character varying(500),
    CONSTRAINT pk_reglages_risques_echelle PRIMARY KEY (reglages_id, axe, rang),
    CONSTRAINT fk_reglages_risques_echelle FOREIGN KEY (reglages_id) REFERENCES public.reglages_risques (id),
    CONSTRAINT ck_reglages_risques_echelle_axe CHECK (axe IN ('PROBABILITE', 'GRAVITE'))
);

-- Niveaux de maîtrise des moyens existants et leur coefficient.
CREATE TABLE public.reglages_risques_maitrise (
    reglages_id uuid NOT NULL,
    rang integer NOT NULL,
    libelle character varying(100) NOT NULL,
    coefficient double precision NOT NULL,
    CONSTRAINT pk_reglages_risques_maitrise PRIMARY KEY (reglages_id, rang),
    CONSTRAINT fk_reglages_risques_maitrise FOREIGN KEY (reglages_id) REFERENCES public.reglages_risques (id),
    CONSTRAINT ck_reglages_risques_maitrise_coefficient CHECK (coefficient BETWEEN 0 AND 1)
);

-- Cases de la matrice personnalisée.
CREATE TABLE public.reglages_risques_matrice (
    reglages_id uuid NOT NULL,
    probabilite integer NOT NULL,
    gravite integer NOT NULL,
    niveau character varying(10) NOT NULL,
    CONSTRAINT pk_reglages_risques_matrice PRIMARY KEY (reglages_id, probabilite, gravite),
    CONSTRAINT fk_reglages_risques_matrice FOREIGN KEY (reglages_id) REFERENCES public.reglages_risques (id),
    CONSTRAINT ck_reglages_risques_matrice_niveau CHECK (niveau IN ('FAIBLE', 'MODERE', 'ELEVE', 'CRITIQUE'))
);

-- Acceptabilité, décision attendue et décideur de chaque niveau de criticité (US-06).
CREATE TABLE public.reglages_risques_niveau (
    reglages_id uuid NOT NULL,
    niveau character varying(10) NOT NULL,
    acceptabilite character varying(15) NOT NULL,
    decision_attendue character varying(255) NOT NULL,
    decideur character varying(100) NOT NULL,
    CONSTRAINT pk_reglages_risques_niveau PRIMARY KEY (reglages_id, niveau),
    CONSTRAINT fk_reglages_risques_niveau FOREIGN KEY (reglages_id) REFERENCES public.reglages_risques (id),
    CONSTRAINT ck_reglages_risques_niveau_acceptabilite CHECK (acceptabilite IN ('ACCEPTABLE', 'TOLERABLE', 'INACCEPTABLE'))
);

-- Fonctionnalités et méthodes basculées à l'écart de ce que propose le niveau de maturité.
CREATE TABLE public.reglages_risques_fonctionnalite (
    reglages_id uuid NOT NULL,
    fonctionnalite character varying(30) NOT NULL,
    active boolean NOT NULL,
    CONSTRAINT pk_reglages_risques_fonctionnalite PRIMARY KEY (reglages_id, fonctionnalite),
    CONSTRAINT fk_reglages_risques_fonctionnalite FOREIGN KEY (reglages_id) REFERENCES public.reglages_risques (id)
);

CREATE TABLE public.reglages_risques_methode (
    reglages_id uuid NOT NULL,
    methode character varying(30) NOT NULL,
    active boolean NOT NULL,
    CONSTRAINT pk_reglages_risques_methode PRIMARY KEY (reglages_id, methode),
    CONSTRAINT fk_reglages_risques_methode FOREIGN KEY (reglages_id) REFERENCES public.reglages_risques (id)
);

-- La fiche garde les axes de ses trois cotations.
ALTER TABLE public.risque ADD COLUMN probabilite_brute integer;
ALTER TABLE public.risque ADD COLUMN gravite_brute integer;
ALTER TABLE public.risque ADD COLUMN probabilite_actuelle integer;
ALTER TABLE public.risque ADD COLUMN gravite_actuelle integer;
ALTER TABLE public.risque ADD COLUMN maitrise_actuelle integer;
ALTER TABLE public.risque ADD COLUMN probabilite_cible integer;
ALTER TABLE public.risque ADD COLUMN gravite_cible integer;
ALTER TABLE public.risque ADD COLUMN maitrise_cible integer;

-- Chaque cotation garde le paramétrage qui l'a classée ; le score suit la règle, plus seulement P × G.
ALTER TABLE public.cotation_risque DROP CONSTRAINT ck_cotation_risque_axes;
ALTER TABLE public.cotation_risque ADD CONSTRAINT ck_cotation_risque_axes
    CHECK (probabilite >= 1 AND gravite >= 1 AND score >= 0);
ALTER TABLE public.cotation_risque ADD COLUMN maitrise integer;
ALTER TABLE public.cotation_risque ADD COLUMN coefficient_maitrise double precision;
ALTER TABLE public.cotation_risque ADD COLUMN regle_calcul character varying(25) DEFAULT 'PRODUIT' NOT NULL;
ALTER TABLE public.cotation_risque ADD COLUMN echelle_probabilite integer DEFAULT 5 NOT NULL;
ALTER TABLE public.cotation_risque ADD COLUMN echelle_gravite integer DEFAULT 5 NOT NULL;
ALTER TABLE public.cotation_risque ADD COLUMN version_reglages bigint DEFAULT 0 NOT NULL;

-- Moyens de maîtrise existants d'un risque (US-12).
CREATE TABLE public.moyen_maitrise (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    risque_id uuid NOT NULL,
    intitule character varying(255) NOT NULL,
    type character varying(15) NOT NULL,
    efficacite character varying(15) NOT NULL,
    document_reference character varying(255),
    description text,
    version bigint DEFAULT 0 NOT NULL,

    CONSTRAINT pk_moyen_maitrise PRIMARY KEY (id),
    CONSTRAINT fk_moyen_maitrise_risque FOREIGN KEY (risque_id) REFERENCES public.risque (id),
    CONSTRAINT ck_moyen_maitrise_type CHECK (type IN ('PREVENTION', 'PROTECTION', 'DETECTION')),
    CONSTRAINT ck_moyen_maitrise_efficacite CHECK (efficacite IN ('NON_EVALUEE', 'INSUFFISANTE', 'PARTIELLE', 'EFFICACE'))
);

CREATE INDEX idx_moyen_maitrise_risque ON public.moyen_maitrise (risque_id);

-- Rapports édités (UC-19 à UC-21) : la demande, ses filtres en clair et le fichier archivé.
CREATE TABLE public.rapport_risques (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    rapport character varying(30) NOT NULL,
    format character varying(10) NOT NULL,
    filtres text,
    periode_debut date,
    periode_fin date,
    statut character varying(10) NOT NULL,
    demande_par_id character varying(255) NOT NULL,
    demande_par_nom character varying(255),
    nom_fichier character varying(255),
    cle_minio character varying(500),
    taille_octets bigint,
    erreur text,
    genere_le timestamp(6) without time zone,

    CONSTRAINT pk_rapport_risques PRIMARY KEY (id),
    CONSTRAINT ck_rapport_risques_rapport CHECK (rapport IN ('REGISTRE_RISQUES', 'REGISTRE_OPPORTUNITES', 'CARTOGRAPHIE',
        'PLAN_TRAITEMENT', 'EVALUATION', 'PAR_PROCESSUS', 'REVUE_DIRECTION')),
    CONSTRAINT ck_rapport_risques_format CHECK (format IN ('PDF', 'WORD', 'EXCEL')),
    CONSTRAINT ck_rapport_risques_statut CHECK (statut IN ('EN_COURS', 'PRET', 'ECHEC'))
);

CREATE INDEX idx_rapport_risques_direction ON public.rapport_risques (direction_id, created_at);
