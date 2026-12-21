package com.qualiapproche.planification.opportunite;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Le formulaire de la fiche ; référence, statut, stratégie et décisions sont attribués par le service. */
@Schema(description = "Saisie d'une opportunité et de son indicateur de bénéfice.")
public record OpportuniteSaisie(
        String intitule,
        String description,
        UUID processusId,
        String porteurId,
        String porteurNom,
        String responsableId,
        String responsableNom,
        String beneficeAttendu,
        String indicateur,
        String unite,
        BigDecimal valeurBase,
        BigDecimal valeurCible,
        List<UUID> risquesIds,
        @Schema(description = "Catégorie paramétrée, qui classe les opportunités ; facultative.")
        UUID categorieId) {

    public OpportuniteSaisie(String intitule, String description, UUID processusId, String porteurId, String porteurNom,
                             String responsableId, String responsableNom, String beneficeAttendu, String indicateur,
                             String unite, BigDecimal valeurBase, BigDecimal valeurCible, List<UUID> risquesIds) {
        this(intitule, description, processusId, porteurId, porteurNom, responsableId, responsableNom, beneficeAttendu,
                indicateur, unite, valeurBase, valeurCible, risquesIds, null);
    }
}
