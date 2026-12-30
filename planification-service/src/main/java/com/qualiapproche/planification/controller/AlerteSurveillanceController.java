package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.AlerteSurveillanceDto;
import com.qualiapproche.planification.dto.ClassementSaisie;
import com.qualiapproche.planification.service.AlerteSurveillanceService;
import com.qualiapproche.planification.utils.PermissionsRisques;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/alertes-surveillance")
@Tag(name = "Risques — alertes de surveillance")
@RequirePermissions(
        update = {PermissionsRisques.COTATION, PermissionsRisques.GESTION},
        read = {PermissionsRisques.LECTURE, PermissionsRisques.GESTION}
)
public class AlerteSurveillanceController {

    private final AlerteSurveillanceService service;

    @Operation(summary = "Les alertes ouvertes (paginées)",
            description = "De la plus récente à la plus ancienne ; page (défaut 0), size (défaut 10), "
                    + "sort (défaut createdAt,desc).")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<Page<AlerteSurveillanceDto>> ouvertes(
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(service.ouvertes(pageable));
    }

    @Operation(summary = "Classer une alerte",
            description = "La justification est obligatoire ; réservé au responsable et à la gestion des risques.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/classement")
    public ResponseEntity<AlerteSurveillanceDto> classer(@PathVariable UUID id, @RequestBody ClassementSaisie saisie) {
        return ResponseEntity.ok(service.classer(id, saisie));
    }

    @Operation(summary = "Demander la réévaluation du risque",
            description = "Clôt l'alerte et rouvre le risque ; sans objet pour une opportunité.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/reevaluation")
    public ResponseEntity<AlerteSurveillanceDto> demanderReevaluation(@PathVariable UUID id) {
        return ResponseEntity.ok(service.demanderReevaluation(id));
    }
}
