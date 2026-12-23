package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.MaitriseDto;
import com.qualiapproche.planification.service.MaitriseDuProcessusService;
import com.qualiapproche.planification.utils.PermissionsPilotage;
import com.qualiapproche.planification.utils.UrlsPilotage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** La zone Z7 « Actions et maîtrise » du tableau de bord (UC-06). */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsPilotage.RACINE)
@Tag(name = "Pilotage — actions et maîtrise")
@RequirePermissions(read = {PermissionsPilotage.LECTURE})
public class MaitriseController {

    private final MaitriseDuProcessusService service;

    @Operation(summary = "Actions et maîtrise du processus",
            description = "Plans d'action, NC, audits, demandes documentaires ; un module indisponible n'empêche pas les autres onglets.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/processus/{processusId}/maitrise")
    public ResponseEntity<MaitriseDto> lire(@PathVariable("processusId") UUID processusId) {
        return ResponseEntity.ok(service.lire(processusId));
    }
}
