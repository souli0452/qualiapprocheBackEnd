package com.qualiapproche.amelioration.controller;

import com.qualiapproche.amelioration.service.impl.MaitriseDuProcessusService;
import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.dto.maitrise.NcDuProcessusDto;
import com.qualiapproche.common.dto.maitrise.PlanActionDuProcessusDto;
import com.qualiapproche.common.response.ApiResponse;
import com.qualiapproche.common.utils.AccesAuProcessus;
import com.qualiapproche.common.utils.UrlsMaitriseDuProcessus;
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
 * Les NC et les plans d'action d'un processus, pour le pilotage par processus (planification-service).
 *
 * <p>Ouvert au service de pilotage (sa ronde nocturne n'a pas d'utilisateur) et aux porteurs des
 * droits de lecture du module, bornés au processus de leur structure sauf portée « toutes
 * structures » ({@link AccesAuProcessus}). Lecture seule : rien ne se traite d'ici.</p>
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Maîtrise du processus", description = "Lectures pour le pilotage par processus")
@RequirePermissions(read = {"nc-read", "nc-write", "NC_READ", "CONSULTATION_NC", "plan-action-read", "ACTIONS_READ"})
public class MaitriseDuProcessusController {

    private final MaitriseDuProcessusService service;
    private final PermissionChecker perm;

    @Operation(summary = "Les NC d'un processus", description = "Émises par lui ou qui lui sont adressées, brouillons exclus.")
    @PreAuthorize("@perm.appelDeService() or @perm.canRead(this)")
    @GetMapping(UrlsMaitriseDuProcessus.NON_CONFORMITES)
    public ResponseEntity<ApiResponse<List<NcDuProcessusDto>>> nonConformites(@PathVariable("structureId") UUID structureId) {
        AccesAuProcessus.exiger(structureId, perm);
        return ResponseEntity.ok(ApiResponse.success(service.nonConformites(structureId)));
    }

    @Operation(summary = "Les actions des plans d'action d'un processus")
    @PreAuthorize("@perm.appelDeService() or @perm.canRead(this)")
    @GetMapping(UrlsMaitriseDuProcessus.PLANS_ACTION)
    public ResponseEntity<ApiResponse<List<PlanActionDuProcessusDto>>> plans(@PathVariable("structureId") UUID structureId) {
        AccesAuProcessus.exiger(structureId, perm);
        return ResponseEntity.ok(ApiResponse.success(service.plans(structureId)));
    }
}
