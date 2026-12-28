package com.qualiapproche.evaluation.dto;

import com.qualiapproche.evaluation.enumeration.StatutRapportGlobal;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Le rapport d'un ou de plusieurs audits. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RapportGlobalDto {
    private UUID id;
    private String reference;
    @NotBlank(message = "L'intitulé du rapport est obligatoire")
    private String intitule;
    private String synthese;
    private String recommandations;
    private String conclusions;
    @NotEmpty(message = "Un rapport couvre au moins un audit")
    private List<UUID> auditIds;
    /** Lecture seule, comme tout ce qui suit. */
    private List<AuditResumeDto> audits;
    /** Vrai pour un pilote : il ne reçoit que la part de ses processus, sans la synthèse commune. */
    private boolean extrait;
    private StatutRapportGlobal statut;
    /** L'étape de validation où il attend. */
    private String etape;
    private String motifRenvoi;
    private LocalDateTime soumisLe;
    private LocalDateTime diffuseLe;
    private List<VisaDuRapportDto> visas;
    /** Le contenu de chaque audit ; à la lecture d'un rapport, pas dans la liste. */
    private List<RapportAuditDto> sections;
}
