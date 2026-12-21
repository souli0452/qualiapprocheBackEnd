--
-- planification-service — V17 : liens vers les enjeux et parties intéressées, indicateurs de risque (KRI).
--
-- NE JAMAIS MODIFIER un script déjà appliqué : Flyway en vérifie l'empreinte.
--

-- UC-23, UC-26 et UC-31 à UC-33 : caches du contexte, liens et surveillance KRI.

CREATE TABLE public.enjeu_ref (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id varchar(255),
    update_by_id varchar(255),
    current_user_full_name varchar(255),
    current_user_email varchar(255),
    current_user_structure varchar(255),
    direction_id uuid NOT NULL,
    id_externe varchar(255) NOT NULL,
    libelle varchar(255) NOT NULL,
    type varchar(20) NOT NULL,
    orientation varchar(20),
    importance varchar(20) NOT NULL,
    source varchar(255) NOT NULL,
    synchronise_le timestamp with time zone NOT NULL,
    obsolete boolean NOT NULL DEFAULT false,
    CONSTRAINT pk_enjeu_ref PRIMARY KEY (id),
    CONSTRAINT uk_enjeu_ref_externe UNIQUE (direction_id, id_externe),
    CONSTRAINT ck_enjeu_ref_type CHECK (type IN ('INTERNE', 'EXTERNE')),
    CONSTRAINT ck_enjeu_ref_orientation CHECK (orientation IS NULL OR orientation IN ('MENACE', 'OPPORTUNITE', 'MIXTE')),
    CONSTRAINT ck_enjeu_ref_importance CHECK (importance IN ('FAIBLE', 'MOYENNE', 'FORTE'))
);

CREATE TABLE public.partie_interessee_ref (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id varchar(255),
    update_by_id varchar(255),
    current_user_full_name varchar(255),
    current_user_email varchar(255),
    current_user_structure varchar(255),
    direction_id uuid NOT NULL,
    id_externe varchar(255) NOT NULL,
    libelle varchar(255) NOT NULL,
    influence varchar(20) NOT NULL,
    source varchar(255) NOT NULL,
    synchronise_le timestamp with time zone NOT NULL,
    obsolete boolean NOT NULL DEFAULT false,
    CONSTRAINT pk_partie_interessee_ref PRIMARY KEY (id),
    CONSTRAINT uk_partie_interessee_ref_externe UNIQUE (direction_id, id_externe),
    CONSTRAINT ck_partie_interessee_ref_influence CHECK (influence IN ('FAIBLE', 'MOYENNE', 'FORTE'))
);

CREATE TABLE public.exigence_pi_ref (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id varchar(255),
    update_by_id varchar(255),
    current_user_full_name varchar(255),
    current_user_email varchar(255),
    current_user_structure varchar(255),
    direction_id uuid NOT NULL,
    id_externe varchar(255) NOT NULL,
    partie_interessee_id uuid NOT NULL,
    libelle varchar(255) NOT NULL,
    satisfaite boolean,
    source varchar(255) NOT NULL,
    synchronise_le timestamp with time zone NOT NULL,
    obsolete boolean NOT NULL DEFAULT false,
    CONSTRAINT pk_exigence_pi_ref PRIMARY KEY (id),
    CONSTRAINT fk_exigence_pi_partie FOREIGN KEY (partie_interessee_id) REFERENCES public.partie_interessee_ref (id),
    CONSTRAINT uk_exigence_pi_ref_externe UNIQUE (direction_id, id_externe)
);

CREATE TABLE public.source_referentiel_contexte (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id varchar(255),
    update_by_id varchar(255),
    current_user_full_name varchar(255),
    current_user_email varchar(255),
    current_user_structure varchar(255),
    direction_id uuid NOT NULL,
    type_referentiel varchar(30) NOT NULL,
    source varchar(255) NOT NULL,
    CONSTRAINT pk_source_referentiel_contexte PRIMARY KEY (id),
    CONSTRAINT uk_source_referentiel_direction UNIQUE (direction_id, type_referentiel),
    CONSTRAINT ck_source_referentiel_type CHECK (type_referentiel IN ('ENJEUX', 'PARTIES_INTERESSEES'))
);

CREATE TABLE public.lien_contexte (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id varchar(255),
    update_by_id varchar(255),
    current_user_full_name varchar(255),
    current_user_email varchar(255),
    current_user_structure varchar(255),
    direction_id uuid NOT NULL,
    enjeu_id uuid,
    partie_interessee_id uuid,
    exigence_pi_id uuid,
    element_type varchar(20) NOT NULL,
    element_id uuid NOT NULL,
    nature varchar(30) NOT NULL,
    justification text NOT NULL,
    obsolete boolean NOT NULL DEFAULT false,
    motif_obsolescence text,
    CONSTRAINT pk_lien_contexte PRIMARY KEY (id),
    CONSTRAINT fk_lien_contexte_enjeu FOREIGN KEY (enjeu_id) REFERENCES public.enjeu_ref (id),
    CONSTRAINT fk_lien_contexte_partie FOREIGN KEY (partie_interessee_id) REFERENCES public.partie_interessee_ref (id),
    CONSTRAINT fk_lien_contexte_exigence FOREIGN KEY (exigence_pi_id) REFERENCES public.exigence_pi_ref (id),
    CONSTRAINT ck_lien_contexte_un_seul_element CHECK (
        (CASE WHEN enjeu_id IS NULL THEN 0 ELSE 1 END
        + CASE WHEN partie_interessee_id IS NULL THEN 0 ELSE 1 END
        + CASE WHEN exigence_pi_id IS NULL THEN 0 ELSE 1 END) = 1),
    CONSTRAINT ck_lien_contexte_element_type CHECK (element_type IN ('RISQUE', 'OPPORTUNITE')),
    CONSTRAINT ck_lien_contexte_nature CHECK (nature IN ('A_L_ORIGINE', 'AGGRAVANT', 'ATTENUANT', 'CONCERNE', 'EXIGENCE')),
    CONSTRAINT ck_lien_contexte_justification CHECK (length(btrim(justification)) > 0)
);

CREATE UNIQUE INDEX uk_lien_contexte_enjeu_actif ON public.lien_contexte
    (direction_id, element_type, element_id, enjeu_id) WHERE enjeu_id IS NOT NULL AND NOT obsolete;
CREATE UNIQUE INDEX uk_lien_contexte_partie_actif ON public.lien_contexte
    (direction_id, element_type, element_id, partie_interessee_id) WHERE partie_interessee_id IS NOT NULL AND NOT obsolete;
CREATE UNIQUE INDEX uk_lien_contexte_exigence_actif ON public.lien_contexte
    (direction_id, element_type, element_id, exigence_pi_id) WHERE exigence_pi_id IS NOT NULL AND NOT obsolete;
CREATE INDEX idx_lien_contexte_element ON public.lien_contexte (direction_id, element_type, element_id) WHERE NOT obsolete;
CREATE INDEX idx_lien_contexte_enjeu ON public.lien_contexte (enjeu_id) WHERE NOT obsolete;
CREATE INDEX idx_lien_contexte_partie ON public.lien_contexte (partie_interessee_id) WHERE NOT obsolete;
CREATE INDEX idx_lien_contexte_exigence ON public.lien_contexte (exigence_pi_id) WHERE NOT obsolete;

CREATE TABLE public.alerte_surveillance (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id varchar(255),
    update_by_id varchar(255),
    current_user_full_name varchar(255),
    current_user_email varchar(255),
    current_user_structure varchar(255),
    direction_id uuid NOT NULL,
    nature varchar(40) NOT NULL,
    element_type varchar(20) NOT NULL,
    element_id uuid NOT NULL,
    source varchar(255) NOT NULL,
    detail text NOT NULL,
    responsable_id varchar(255),
    cle_unicite varchar(255) NOT NULL,
    statut varchar(30) NOT NULL,
    classement_motif text,
    classe_le timestamp with time zone,
    classe_par varchar(255),
    CONSTRAINT pk_alerte_surveillance PRIMARY KEY (id),
    CONSTRAINT uk_alerte_surveillance_cle UNIQUE (cle_unicite),
    CONSTRAINT ck_alerte_surveillance_nature CHECK (nature IN ('CONTEXTE_IMPORTANCE_MODIFIEE',
        'EXIGENCE_NON_SATISFAITE', 'CONTEXTE_SUPPRIME', 'KRI_SEUIL_ALERTE', 'KRI_SEUIL_CRITIQUE', 'KRI_MESURE_DUE')),
    CONSTRAINT ck_alerte_surveillance_element CHECK (element_type IN ('RISQUE', 'OPPORTUNITE')),
    CONSTRAINT ck_alerte_surveillance_statut CHECK (statut IN ('OUVERTE', 'CLASSEE', 'REEVALUATION_DEMANDEE')),
    CONSTRAINT ck_alerte_surveillance_classement CHECK (statut = 'OUVERTE' OR classe_le IS NOT NULL)
);

CREATE INDEX idx_alerte_surveillance_ouvertes ON public.alerte_surveillance (direction_id, created_at DESC)
    WHERE statut = 'OUVERTE';
CREATE INDEX idx_alerte_surveillance_element ON public.alerte_surveillance (element_type, element_id);

CREATE TABLE public.indicateur_suivi (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id varchar(255),
    update_by_id varchar(255),
    current_user_full_name varchar(255),
    current_user_email varchar(255),
    current_user_structure varchar(255),
    direction_id uuid NOT NULL,
    risque_id uuid NOT NULL,
    nature varchar(20) NOT NULL,
    libelle varchar(255) NOT NULL,
    unite varchar(30),
    seuil_alerte numeric(19, 4) NOT NULL,
    seuil_critique numeric(19, 4) NOT NULL,
    sens_seuil varchar(20) NOT NULL,
    frequence varchar(20) NOT NULL,
    valeur_base numeric(19, 4),
    valeur_cible numeric(19, 4),
    prochaine_mesure_due date NOT NULL,
    actif boolean NOT NULL DEFAULT true,
    version bigint NOT NULL DEFAULT 0,
    CONSTRAINT pk_indicateur_suivi PRIMARY KEY (id),
    CONSTRAINT fk_indicateur_suivi_risque FOREIGN KEY (risque_id) REFERENCES public.risque (id),
    CONSTRAINT ck_indicateur_suivi_nature CHECK (nature IN ('KRI', 'BENEFICE')),
    CONSTRAINT ck_indicateur_suivi_sens CHECK (sens_seuil IN ('HAUT_RISQUE', 'BAS_RISQUE')),
    CONSTRAINT ck_indicateur_suivi_frequence CHECK (frequence IN
        ('QUOTIDIENNE', 'HEBDOMADAIRE', 'MENSUELLE', 'TRIMESTRIELLE', 'ANNUELLE')),
    CONSTRAINT ck_indicateur_suivi_seuils CHECK ((sens_seuil = 'HAUT_RISQUE' AND seuil_alerte < seuil_critique)
        OR (sens_seuil = 'BAS_RISQUE' AND seuil_alerte > seuil_critique))
);

CREATE INDEX idx_indicateur_suivi_risque ON public.indicateur_suivi (direction_id, risque_id);
CREATE INDEX idx_indicateur_suivi_echeance ON public.indicateur_suivi (prochaine_mesure_due) WHERE actif;

CREATE TABLE public.mesure_indicateur (
    id uuid NOT NULL,
    created_at timestamp(6) without time zone,
    update_at timestamp(6) without time zone,
    created_by_id varchar(255),
    update_by_id varchar(255),
    current_user_full_name varchar(255),
    current_user_email varchar(255),
    current_user_structure varchar(255),
    direction_id uuid NOT NULL,
    indicateur_id uuid NOT NULL,
    date_mesure date NOT NULL,
    valeur numeric(19, 4) NOT NULL,
    commentaire text,
    niveau varchar(20) NOT NULL,
    CONSTRAINT pk_mesure_indicateur PRIMARY KEY (id),
    CONSTRAINT fk_mesure_indicateur_indicateur FOREIGN KEY (indicateur_id) REFERENCES public.indicateur_suivi (id),
    CONSTRAINT uk_mesure_indicateur_date UNIQUE (indicateur_id, date_mesure),
    CONSTRAINT ck_mesure_indicateur_niveau CHECK (niveau IN ('NORMAL', 'ALERTE', 'CRITIQUE'))
);

CREATE INDEX idx_mesure_indicateur_historique ON public.mesure_indicateur (indicateur_id, date_mesure DESC);
