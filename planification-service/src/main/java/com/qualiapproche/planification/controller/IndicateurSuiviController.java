package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.IndicateurSuiviDto;
import com.qualiapproche.planification.dto.IndicateurSuiviSaisie;
import com.qualiapproche.planification.dto.MesureDto;
import com.qualiapproche.planification.service.SurveillanceKriService;
import com.qualiapproche.planification.utils.PermissionsRisques;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/indicateurs-suivi")
@Tag(name = "Risques — indicateurs de surveillance")
@RequirePermissions(
        create = {PermissionsRisques.GESTION},
        update = {PermissionsRisques.GESTION},
        read = {PermissionsRisques.LECTURE, PermissionsRisques.GESTION}
)
public class IndicateurSuiviController {

    private final SurveillanceKriService service;

    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/risques/{risqueId}")
    public ResponseEntity<IndicateurSuiviDto> creer(@PathVariable UUID risqueId, @RequestBody IndicateurSuiviSaisie saisie) {
        return ResponseEntity.ok(service.creer(risqueId, saisie));
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/risques/{risqueId}")
    public ResponseEntity<List<IndicateurSuiviDto>> indicateurs(@PathVariable UUID risqueId) {
        return ResponseEntity.ok(service.indicateurs(risqueId));
    }

    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/{id}")
    public ResponseEntity<IndicateurSuiviDto> modifier(@PathVariable UUID id, @RequestBody IndicateurSuiviSaisie saisie) {
        return ResponseEntity.ok(service.modifier(id, saisie));
    }

    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/desactivation")
    public ResponseEntity<IndicateurSuiviDto> desactiver(@PathVariable UUID id) {
        return ResponseEntity.ok(service.desactiver(id));
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}/mesures")
    public ResponseEntity<List<MesureDto>> historique(@PathVariable UUID id) {
        return ResponseEntity.ok(service.historique(id));
    }
}
