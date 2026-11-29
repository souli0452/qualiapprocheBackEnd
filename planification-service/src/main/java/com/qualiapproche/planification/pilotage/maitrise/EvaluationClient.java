package com.qualiapproche.planification.pilotage.maitrise;

import com.qualiapproche.common.dto.maitrise.AuditDuProcessusDto;
import com.qualiapproche.common.utils.UrlsMaitriseDuProcessus;
import com.qualiapproche.planification.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;
import java.util.UUID;

/** Le module Audits (evaluation-service) : les audits d'un processus. */
@FeignClient(name = "evaluation-service", configuration = FeignConfig.class)
public interface EvaluationClient {

    @GetMapping(UrlsMaitriseDuProcessus.AUDITS)
    List<AuditDuProcessusDto> audits(@PathVariable("structureId") UUID structureId);
}
