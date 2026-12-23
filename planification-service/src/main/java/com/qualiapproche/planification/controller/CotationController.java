package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.CotationDto;
import com.qualiapproche.planification.dto.CotationSaisie;
import com.qualiapproche.planification.dto.RisqueDto;
import com.qualiapproche.planification.service.RisqueService;
import com.qualiapproche.planification.utils.PermissionsRisques;
import com.qualiapproche.planification.utils.UrlsRisques;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Les cotations d'un risque : se lisent avec le registre, se saisissent avec {@code RSK_ASSESS}. */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsRisques.RISQUES + "/{id}/cotations")
@Tag(name = "Risques — cotations")
@RequirePermissions(
        create = {PermissionsRisques.COTATION, PermissionsRisques.GESTION},
        read = {PermissionsRisques.LECTURE, PermissionsRisques.GESTION}
)
public class CotationController {

    private final RisqueService service;

    @Operation(summary = "L'historique des cotations", description = "La plus récente d'abord.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<List<CotationDto>> historique(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.cotations(id));
    }

    @Operation(summary = "Coter le risque", description = "Brute, actuelle ou cible ; probabilité et gravité sur l'échelle des réglages.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping
    public ResponseEntity<RisqueDto> coter(@PathVariable("id") UUID id, @RequestBody CotationSaisie saisie) {
        return ResponseEntity.ok(service.coter(id, saisie));
    }
}
