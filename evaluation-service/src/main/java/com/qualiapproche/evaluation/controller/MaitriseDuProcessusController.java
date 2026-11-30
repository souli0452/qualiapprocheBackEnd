package com.qualiapproche.evaluation.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.dto.maitrise.AuditDuProcessusDto;
import com.qualiapproche.common.response.ApiResponse;
import com.qualiapproche.common.utils.AccesAuProcessus;
import com.qualiapproche.common.utils.UrlsMaitriseDuProcessus;
import com.qualiapproche.evaluation.service.MaitriseDuProcessusService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Les audits d'un processus, pour le pilotage par processus (planification-service) : ouvert au
 * service de pilotage et aux lecteurs des audits, bornés au processus de leur structure sauf portée
 * « toutes structures ». Lecture seule.
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Maîtrise du processus", description = "Lectures pour le pilotage par processus")
@RequirePermissions(read = {"audit-read", "audit-write", "audit-conduct", "audit-validate"})
public class MaitriseDuProcessusController {

    private final MaitriseDuProcessusService service;
    private final PermissionChecker perm;

    @Operation(summary = "Les audits d'un processus", description = "Du plus récent au plus ancien, avec leur retard.")
    @PreAuthorize("@perm.appelDeService() or @perm.canRead(this)")
    @GetMapping(UrlsMaitriseDuProcessus.AUDITS)
    public ResponseEntity<ApiResponse<List<AuditDuProcessusDto>>> audits(@PathVariable("structureId") UUID structureId) {
        AccesAuProcessus.exiger(structureId, perm);
        return ResponseEntity.ok(ApiResponse.success(service.audits(structureId)));
    }
}
