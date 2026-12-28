package com.qualiapproche.evaluation.dto;

import com.qualiapproche.evaluation.enumeration.StatutDemande;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Une demande de modification d'un programme approuvé. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DemandeDeModificationDto {
    private UUID id;
    private UUID programmeId;
    @NotBlank(message = "Dites pourquoi le programme doit changer")
    private String motif;
    @Valid
    @NotEmpty(message = "Une demande porte au moins un changement")
    private List<LigneDeModificationDto> lignes;
    /** Lecture seule, comme tout ce qui suit. */
    private StatutDemande statut;
    private String observation;
    private String demandeePar;
    private LocalDateTime demandeeLe;
    private String decideePar;
    private LocalDateTime decideeLe;
}
