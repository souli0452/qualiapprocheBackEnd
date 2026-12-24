package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.MesureDto;
import com.qualiapproche.planification.dto.MesureSaisie;
import com.qualiapproche.planification.service.SurveillanceKriService;
import com.qualiapproche.planification.utils.PermissionsRisques;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/indicateurs-suivi")
@Tag(name = "Risques — mesures des indicateurs")
@RequirePermissions(create = {PermissionsRisques.COTATION, PermissionsRisques.GESTION})
public class MesureIndicateurController {

    private final SurveillanceKriService service;

    @Operation(summary = "Saisir une mesure", description = "Date et valeur obligatoires ; une seule mesure par date.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/{id}/mesures")
    public ResponseEntity<MesureDto> mesurer(@PathVariable UUID id, @RequestBody MesureSaisie saisie) {
        return ResponseEntity.ok(service.mesurer(id, saisie));
    }
}
