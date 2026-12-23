package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.entities.HabilitationProcessus;
import com.qualiapproche.planification.enumeration.MotifFin;
import com.qualiapproche.planification.enumeration.RoleSurLeProcessus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.UUID;

/** Une habilitation, telle que l'écran Configurations › Pilotage › Habilitations la liste. */
@Schema(description = "Nomination d'une personne comme pilote ou copilote d'un processus.")
public record HabilitationDto(
        UUID id,
        @Schema(description = "Identifiant Keycloak de la personne.")
        String utilisateurId,
        @Schema(description = "Nom relevé à la nomination.", example = "Awa Ouédraogo")
        String utilisateurNom,
        String utilisateurEmail,
        @Schema(description = "Le processus : structure SERVICE du référentiel.")
        UUID structureId,
        @Schema(example = "Gestion des systèmes d'information")
        String structureLibelle,
        @Schema(description = "PILOTE ou COPILOTE.")
        RoleSurLeProcessus role,
        LocalDate dateDebut,
        @Schema(description = "Vide : en cours. Sinon, le jour où l'habilitation a cessé de valoir.")
        LocalDate dateFin,
        MotifFin motifFin,
        boolean enCours) {

    public static HabilitationDto de(HabilitationProcessus h) {
        return new HabilitationDto(h.getId(), h.getUtilisateurId(), h.getUtilisateurNom(), h.getUtilisateurEmail(),
                h.getStructureId(), h.getStructureLibelle(), h.getRole(), h.getDateDebut(), h.getDateFin(),
                h.getMotifFin(), h.enCours());
    }
}
