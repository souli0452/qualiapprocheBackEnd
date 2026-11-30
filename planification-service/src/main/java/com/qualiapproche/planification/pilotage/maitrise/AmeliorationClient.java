package com.qualiapproche.planification.pilotage.maitrise;

import com.qualiapproche.common.dto.NiveauNonConformiteDto;
import com.qualiapproche.common.dto.NonConformiteDto;
import com.qualiapproche.common.dto.TypeNonConformiteDto;
import com.qualiapproche.common.dto.maitrise.NcDuProcessusDto;
import com.qualiapproche.common.dto.maitrise.PlanActionDuProcessusDto;
import com.qualiapproche.common.utils.ApiUrls;
import com.qualiapproche.common.utils.UrlsMaitriseDuProcessus;
import com.qualiapproche.planification.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.UUID;

/** Le module Non-conformités (amelioration-service) : ses NC et plans d'action par processus, et la création d'une NC. */
@FeignClient(name = "amelioration-service", configuration = FeignConfig.class)
public interface AmeliorationClient {

    @GetMapping(UrlsMaitriseDuProcessus.NON_CONFORMITES)
    List<NcDuProcessusDto> nonConformites(@PathVariable("structureId") UUID structureId);

    @GetMapping(UrlsMaitriseDuProcessus.PLANS_ACTION)
    List<PlanActionDuProcessusDto> plans(@PathVariable("structureId") UUID structureId);

    /** Crée la NC sous le nom du déclarant ; {@code soumettre} la porte d'emblée au pilote du processus. */
    @PostMapping(ApiUrls.NON_CONFORMITE_ROOT_URL + "/create")
    NonConformiteDto creer(@RequestBody NonConformiteDto nc, @RequestParam("soumettre") boolean soumettre);

    @GetMapping(ApiUrls.TYPE_NON_CONFORMITE_ROOT_URL + ApiUrls.GET_ALL_TYPE_NON_CONFORMITE)
    PageDeTypes types(@RequestParam("size") int taille);

    @GetMapping(ApiUrls.NIVEAU_NON_CONFORMITE_ROOT_URL + ApiUrls.GET_ALL_NIVEAU_NON_CONFORMITE)
    PageDeNiveaux niveaux(@RequestParam("size") int taille);

    /** Le seul contenu d'une page : le nom finit en « Page » pour que le décodeur la reconnaisse. */
    record PageDeTypes(List<TypeNonConformiteDto> content) {
    }

    record PageDeNiveaux(List<NiveauNonConformiteDto> content) {
    }
}
