package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.ReglagesPilotageDto;
import com.qualiapproche.planification.service.ReglagesPilotageService;
import com.qualiapproche.planification.utils.PermissionsPilotage;
import com.qualiapproche.planification.utils.UrlsPilotage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Les réglages généraux du pilotage : se lisent avec le pilotage, se modifient avec {@code pilotage-config}. */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsPilotage.REGLAGES)
@Tag(name = "Pilotage — paramétrage")
@RequirePermissions(
        update = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION},
        read = {PermissionsPilotage.LECTURE, PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_LECTURE}
)
public class ReglagesPilotageController {

    private final ReglagesPilotageService service;

    @Operation(summary = "Les réglages du pilotage")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<ReglagesPilotageDto> lire() {
        return ResponseEntity.ok(service.lire());
    }

    @Operation(summary = "Modifier les réglages du pilotage")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping
    public ResponseEntity<ReglagesPilotageDto> modifier(@RequestBody ReglagesPilotageDto saisie) {
        return ResponseEntity.ok(service.modifier(saisie));
    }
}
