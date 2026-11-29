--
-- planification-service — V7 : les exports du tableau de bord (M15, phase 6).
--
-- Chaque demande d'export (UC-07) laisse une ligne : le processus, la période exportée, le
-- contenu (tableau de bord complet, synthèse, indicateurs), le format (PDF ou Word), et le fichier
-- produit, archivé sur le serveur d'objets. Une génération en échec reste visible, et se relance.
--
-- Contenu et format sont des énumérations : le rendu en dépend, ils ne s'administrent pas.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

CREATE TABLE public.export_rapport (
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
    fenetre character varying(30) NOT NULL,
    date_debut date NOT NULL,
    date_fin date NOT NULL,
    modele character varying(15) NOT NULL,
    format character varying(10) NOT NULL,
    statut character varying(10) NOT NULL,
    demande_par_id character varying(255) NOT NULL,
    demande_par_nom character varying(255),
    nom_fichier character varying(255),
    cle_minio character varying(500),
    taille_octets bigint,
    erreur text,
    genere_le timestamp(6) without time zone,

    CONSTRAINT pk_export_rapport PRIMARY KEY (id),
    CONSTRAINT fk_export_rapport_exercice FOREIGN KEY (exercice_id) REFERENCES public.exercice (id),
    CONSTRAINT ck_export_rapport_modele CHECK (modele IN ('COMPLET', 'SYNTHESE', 'INDICATEURS')),
    CONSTRAINT ck_export_rapport_format CHECK (format IN ('PDF', 'WORD')),
    CONSTRAINT ck_export_rapport_statut CHECK (statut IN ('EN_COURS', 'PRET', 'ECHEC'))
);

CREATE INDEX idx_export_rapport_processus ON public.export_rapport (structure_id, created_at DESC);
