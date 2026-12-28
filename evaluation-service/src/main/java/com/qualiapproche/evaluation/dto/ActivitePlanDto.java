package com.qualiapproche.evaluation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import static com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(NON_NULL)
public class ActivitePlanDto {
    private UUID id;
    private java.time.LocalDate jour;
    private String horaireDebut;
    private String horaireFin;
    @NotBlank
    private String libelleActivite;
    private String processusConcerne;
    private String auditeur;
    private String personnesAuditees;
    /** Les comptes des personnes nommées : facultatifs, ils départagent deux homonymes. */
    private java.util.List<String> auditeurIds;
    private java.util.List<String> personnesAuditeesIds;
}
