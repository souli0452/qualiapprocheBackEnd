package com.qualiapproche.planification.pilotage.maitrise;

import com.qualiapproche.common.dto.maitrise.AuditDuProcessusDto;
import com.qualiapproche.common.dto.maitrise.DemandeDocumentDuProcessusDto;
import com.qualiapproche.common.dto.maitrise.NcDuProcessusDto;
import com.qualiapproche.common.dto.maitrise.PlanActionDuProcessusDto;
import com.qualiapproche.planification.risque.RisqueResumeDto;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/** La zone Z7 « Actions et maîtrise » d'un processus (UC-06) : ce qui est engagé, et ce qui menace sa maîtrise. */
@Schema(description = "Plans d'action, NC, audits, documents, risques et opportunités du processus — en lecture seule.")
public record MaitriseDto(
        UUID processusId,
        OngletDto<PlanActionDuProcessusDto> plansAction,
        OngletDto<NcDuProcessusDto> nonConformites,
        OngletDto<AuditDuProcessusDto> audits,
        OngletDto<DemandeDocumentDuProcessusDto> documents,
        @Schema(description = "Les risques du processus ; les opportunités les rejoindront.") OngletDto<RisqueResumeDto> risquesEtOpportunites) {
}
