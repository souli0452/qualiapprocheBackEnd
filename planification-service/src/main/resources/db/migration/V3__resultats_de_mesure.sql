--
-- planification-service — V3 : résultats de mesure et pièces justificatives (M15, phase 2).
--
-- Un résultat par période de mesure. Saisi en brouillon, il est soumis au pilote du processus par
-- le circuit de validation de workflow-service (famille RESULTAT_MESURE) ; seul un résultat validé
-- entrera dans les calculs. L'historique des décisions est celui du circuit, et le journal du
-- pilotage garde chaque soumission, validation et rejet, avec l'ancienne valeur d'une correction.
--
-- Les décisions prises depuis l'écran du circuit reviennent par le courtier
-- (qualisira.circuit.rappels.planification-service) ; message_traite en écarte les relivraisons.
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

CREATE TABLE public.resultat_mesure (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    periode_mesure_id uuid NOT NULL,
    indicateur_id uuid NOT NULL,
    structure_id uuid NOT NULL,
    valeur numeric(12,4) NOT NULL,
    commentaire text,
    facteurs_contribution text,
    statut character varying(10) NOT NULL,
    saisi_par_id character varying(255) NOT NULL,
    saisi_par_nom character varying(255),
    date_saisie timestamp(6) without time zone NOT NULL,
    date_soumission timestamp(6) without time zone,
    valide_par_id character varying(255),
    valide_par_nom character varying(255),
    date_validation timestamp(6) without time zone,
    motif_rejet text,
    version bigint DEFAULT 0 NOT NULL,

    CONSTRAINT pk_resultat_mesure PRIMARY KEY (id),
    CONSTRAINT uk_resultat_mesure_periode UNIQUE (periode_mesure_id),
    CONSTRAINT fk_resultat_mesure_periode FOREIGN KEY (periode_mesure_id) REFERENCES public.periode_mesure (id),
    CONSTRAINT fk_resultat_mesure_indicateur FOREIGN KEY (indicateur_id) REFERENCES public.indicateur (id),
    CONSTRAINT ck_resultat_mesure_statut CHECK (statut IN ('BROUILLON', 'SOUMIS', 'VALIDE', 'REJETE'))
);

CREATE INDEX idx_resultat_mesure_processus ON public.resultat_mesure (structure_id, statut);
CREATE INDEX idx_resultat_mesure_indicateur ON public.resultat_mesure (indicateur_id);

-- Pièce justificative d'un résultat : le fichier est sur le serveur d'objets, la base n'en garde que la référence.
CREATE TABLE public.piece_justificative (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id character varying(255),
    update_by_id character varying(255),
    current_user_full_name character varying(255),
    current_user_email character varying(255),
    current_user_structure character varying(255),
    direction_id uuid,

    resultat_mesure_id uuid NOT NULL,
    nom character varying(255) NOT NULL,
    ext character varying(20),
    type character varying(150),
    url character varying(500) NOT NULL,

    CONSTRAINT pk_piece_justificative PRIMARY KEY (id),
    CONSTRAINT fk_piece_justificative_resultat FOREIGN KEY (resultat_mesure_id) REFERENCES public.resultat_mesure (id)
);

CREATE INDEX idx_piece_justificative_resultat ON public.piece_justificative (resultat_mesure_id);

-- Les messages déjà reçus du courtier (common, Dedoublonnage).
CREATE TABLE public.message_traite (
    id      uuid      NOT NULL,
    recu_le timestamp NOT NULL,
    CONSTRAINT message_traite_pkey PRIMARY KEY (id)
);
