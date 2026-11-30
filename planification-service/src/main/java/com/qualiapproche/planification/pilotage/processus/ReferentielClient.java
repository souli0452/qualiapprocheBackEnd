package com.qualiapproche.planification.pilotage.processus;

import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.planification.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.UUID;

import static com.qualiapproche.common.utils.ApiUrls.ROOT_STRUCTURE_API;
import static com.qualiapproche.common.utils.ApiUrls.STRUCTURE_BY_ID;

/** Les structures du référentiel : un processus en est une, de type SERVICE. */
@FeignClient(name = "referentiel-service", configuration = FeignConfig.class)
public interface ReferentielClient {

    @GetMapping(ROOT_STRUCTURE_API + STRUCTURE_BY_ID)
    StructureDto structure(@PathVariable("id") UUID id);

    /** Les structures d'une direction, d'un type donné ; la réponse est une page. */
    @GetMapping(ROOT_STRUCTURE_API)
    PageDeStructures structures(@RequestParam("typeStructure") String typeStructure,
                                @RequestParam("directionId") UUID directionId,
                                @RequestParam("size") int taille);

    /** Le seul contenu d'une page de structures : le nom finit en « Page » pour que le décodeur la reconnaisse. */
    record PageDeStructures(List<StructureDto> content) {
    }
}
