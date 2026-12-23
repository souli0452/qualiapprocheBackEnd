package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.ObjetCible;
import com.qualiapproche.planification.enumeration.StatutAlerte;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.UUID;

/** Une alerte de la zone Z3 et de la fenêtre « Notifications du pilotage ». */
@Schema(description = "Alerte de pilotage : la règle, son niveau, l'objet à ouvrir et l'action proposée.")
public record AlerteDto(
        UUID id,
        @Schema(example = "AL-01") String regle,
        String regleLibelle,
        String niveau,
        String niveauLibelle,
        String niveauCouleur,
        int niveauRang,
        ObjetCible objetType,
        UUID objetId,
        String message,
        @Schema(example = "Déclarer une NC") String actionRecommandee,
        LocalDateTime dateDetection,
        StatutAlerte statut,
        String traiteeParNom,
        @Schema(description = "La NC déclarée sur cet indicateur depuis le pilotage, s'il y en a une (AL-01).") UUID ncLieeId,
        String ncLieeNumero) {
}
