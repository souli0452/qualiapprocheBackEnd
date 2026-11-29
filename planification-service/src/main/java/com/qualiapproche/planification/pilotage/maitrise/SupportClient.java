package com.qualiapproche.planification.pilotage.maitrise;

import com.qualiapproche.common.dto.maitrise.DemandeDocumentDuProcessusDto;
import com.qualiapproche.common.utils.UrlsMaitriseDuProcessus;
import com.qualiapproche.planification.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;
import java.util.UUID;

/** Le module Documents (support-service) : les demandes documentaires d'un processus. */
@FeignClient(name = "support-service", configuration = FeignConfig.class)
public interface SupportClient {

    @GetMapping(UrlsMaitriseDuProcessus.DEMANDES_DOCUMENT)
    List<DemandeDocumentDuProcessusDto> demandes(@PathVariable("structureId") UUID structureId);
}
