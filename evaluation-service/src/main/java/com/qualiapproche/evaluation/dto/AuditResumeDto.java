package com.qualiapproche.evaluation.dto;

import com.qualiapproche.evaluation.enumeration.StatutAudit;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.UUID;

/** Un audit cité par un programme ou un rapport. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditResumeDto {
    private UUID id;
    private String reference;
    private UUID processusId;
    private LocalDate dateDebutPrevue;
    private LocalDate dateFinPrevue;
    private StatutAudit statut;
}
