package com.qualiapproche.evaluation.dto;

import com.qualiapproche.evaluation.enumeration.NatureDeModification;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Ce qu'une demande change à un audit ; une valeur absente veut dire « inchangée ». */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LigneDeModificationDto {
    @NotNull(message = "Chaque changement désigne son audit")
    private UUID auditId;
    private String auditReference;
    @NotNull(message = "Chaque changement dit sa nature : MODIFICATION, AJOUT ou ANNULATION")
    private NatureDeModification nature;
    private LocalDate dateDebutPrevue;
    private LocalDate dateFinPrevue;
    private UUID processusId;
    private UUID responsableEquipeId;
    /** Absente : équipe inchangée. Vide : plus aucun auditeur associé. */
    private List<UUID> membreEquipeIds;
    /** Lecture seule : pourquoi l'approbation n'a pas pu appliquer ce changement. */
    private String nonAppliquee;
}
