package com.qualiapproche.evaluation.dto;

import com.qualiapproche.evaluation.enumeration.StatutProgramme;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Le programme annuel d'audit, avec les audits qu'il porte. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProgrammeAuditDto {
    private UUID id;
    /** Attribuée à la création. */
    private String reference;
    @NotNull(message = "L'année du programme est obligatoire")
    private Integer annee;
    private String intitule;
    private String objectifs;
    /** Lecture seule, comme tout ce qui suit. */
    private int version;
    private StatutProgramme statut;
    private String observation;
    private LocalDateTime soumisLe;
    private LocalDateTime approuveLe;
    private String approuvePar;
    private List<AuditResumeDto> audits;
}
