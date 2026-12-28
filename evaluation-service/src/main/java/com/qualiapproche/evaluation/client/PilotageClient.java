package com.qualiapproche.evaluation.client;

import com.qualiapproche.evaluation.config.FeignConfig;
import com.qualiapproche.evaluation.dto.ProcessusPiloteDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

/**
 * Le pilotage par processus (planification-service), qui seul dit qui pilote quoi : un processus y a
 * au plus un pilote, une personne peut en piloter plusieurs.
 */
@FeignClient(name = "planification-service", configuration = FeignConfig.class)
public interface PilotageClient {

    /** Les processus que l'appelant peut ouvrir, et à quel titre. */
    @GetMapping("/api/v1/pilotage/processus")
    List<ProcessusPiloteDto> mesProcessus();
}
