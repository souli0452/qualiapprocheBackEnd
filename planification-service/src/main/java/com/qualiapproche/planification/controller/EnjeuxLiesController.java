package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.LienDepuisEnjeuSaisie;
import com.qualiapproche.planification.dto.LienPublie;
import com.qualiapproche.planification.dto.LiensPublies;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.service.EnjeuxLiesService;
import com.qualiapproche.planification.utils.PermissionsRisques;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Les liens vers les enjeux, pour contexte-service : lectures et transfert sont réservés aux services, lier se fait au nom de l'utilisateur. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/enjeux-lies")
@Tag(name = "Risques — entre services")
@RequirePermissions(create = {PermissionsRisques.LECTURE, PermissionsRisques.GESTION})
public class EnjeuxLiesController {

    private final EnjeuxLiesService service;

    @Operation(summary = "Les risques et opportunités liés aux enjeux d'une direction")
    @PreAuthorize("@perm.appelDeService()")
    @GetMapping
    public ResponseEntity<LiensPublies> liens(@RequestParam("directionId") UUID directionId) {
        return ResponseEntity.ok(service.liens(directionId));
    }

    @Operation(summary = "Lire un risque ou une opportunité à lier", description = "Réservé aux services.")
    @PreAuthorize("@perm.appelDeService()")
    @GetMapping("/elements/{type}/{id}")
    public ResponseEntity<LienPublie> element(@PathVariable("type") TypeElementRO type, @PathVariable("id") UUID id,
                                              @RequestParam("directionId") UUID directionId) {
        return ResponseEntity.ok(service.element(type, id, directionId));
    }

    @Operation(summary = "Lier un élément à un enjeu", description = "Au nom de l'utilisateur, qui doit pouvoir lire les risques.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> lier(@RequestBody LienDepuisEnjeuSaisie saisie) {
        service.lier(saisie);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Reporter sur un enjeu les liens d'un autre, qu'il absorbe")
    @PreAuthorize("@perm.appelDeService()")
    @PostMapping("/transfert")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> transferer(@RequestParam("directionId") UUID directionId, @RequestParam("de") UUID de,
                                           @RequestParam("vers") UUID vers) {
        service.transferer(directionId, de, vers);
        return ResponseEntity.noContent().build();
    }
}
