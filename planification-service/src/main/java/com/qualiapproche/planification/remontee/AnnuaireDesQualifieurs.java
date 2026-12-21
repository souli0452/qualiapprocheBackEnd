package com.qualiapproche.planification.remontee;

import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.planification.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "user-service", contextId = "annuaireDesQualifieurs", configuration = FeignConfig.class)
public interface AnnuaireDesQualifieurs {

    @GetMapping("/api/v1/roles/{role}/users")
    List<DestinataireDto> porteursDuRole(@PathVariable("role") String role,
                                         @RequestParam(value = "structureId", required = false) String structureId);
}
