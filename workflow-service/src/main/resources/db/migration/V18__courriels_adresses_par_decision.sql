-- Ce que les modules disent de leurs dossiers : les courriels nomment l'intitulé, le processus, la
-- criticité, et s'adressent aux personnes que le dossier désigne. Une ligne par ressource, et non
-- par instance : un risque rouvre un circuit à chaque revue, et sa description lui survit.
CREATE TABLE public.workflow_description_dossier (
    resource_id varchar(255) NOT NULL PRIMARY KEY,
    valeurs     text         NOT NULL,
    decrite_le  timestamp(6) with time zone
);

-- Le modèle d'un courriel dépendait déjà de la décision ; ses destinataires aussi. Un risque rejeté
-- s'annonce à son déclarant, et non au responsable qualité qui vient de le rejeter.
ALTER TABLE public.workflow_transition
    ADD COLUMN destinataire_courriel varchar(80),
    ADD COLUMN copie_courriel varchar(255);

COMMENT ON COLUMN public.workflow_transition.destinataire_courriel IS
    'Qui prévenir de cette décision : RÔLE, RÔLE@PORTÉE ou @PERSONNE. Vide, le destinataire de l''étape.';
COMMENT ON COLUMN public.workflow_transition.copie_courriel IS
    'Qui mettre en copie : mêmes désignations, séparées par des virgules.';
