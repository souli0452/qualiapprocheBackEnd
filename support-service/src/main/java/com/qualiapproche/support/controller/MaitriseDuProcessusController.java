package com.qualiapproche.support.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.dto.maitrise.DemandeDocumentDuProcessusDto;
import com.qualiapproche.common.response.ApiResponse;
import com.qualiapproche.common.utils.AccesAuProcessus;
import com.qualiapproche.common.utils.UrlsMaitriseDuProcessus;
import com.qualiapproche.support.service.MaitriseDuProcessusService;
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
 * Les demandes documentaires d'un processus, pour le pilotage par processus (planification-service) :
 * ouvert au service de pilotage et aux lecteurs des demandes, bornés au processus de leur structure
 * sauf portée « toutes structures ». Lecture seule.
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Maîtrise du processus", description = "Lectures pour le pilotage par processus")
@RequirePermissions(read = {"demande-document-read", "demande-document-write", "document-read", "document-write"})
public class MaitriseDuProcessusController {

    private final MaitriseDuProcessusService service;
    private final PermissionChecker perm;

    @Operation(summary = "Les demandes documentaires d'un processus", description = "De la plus récente à la plus ancienne.")
    @PreAuthorize("@perm.appelDeService() or @perm.canRead(this)")
    @GetMapping(UrlsMaitriseDuProcessus.DEMANDES_DOCUMENT)
    public ResponseEntity<ApiResponse<List<DemandeDocumentDuProcessusDto>>> demandes(@PathVariable("structureId") UUID structureId) {
        AccesAuProcessus.exiger(structureId, perm);
        return ResponseEntity.ok(ApiResponse.success(service.demandes(structureId)));
    }
}
