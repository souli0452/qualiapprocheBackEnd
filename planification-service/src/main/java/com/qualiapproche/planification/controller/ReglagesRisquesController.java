package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.ReglagesRisquesDto;
import com.qualiapproche.planification.service.ReglagesRisquesService;
import com.qualiapproche.planification.utils.PermissionsRisques;
import com.qualiapproche.planification.utils.UrlsRisques;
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

/** Les réglages du module Risques : se lisent avec le registre, se modifient avec {@code RSK_CONFIG}. */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsRisques.REGLAGES)
@Tag(name = "Risques — réglages")
@RequirePermissions(
        update = {PermissionsRisques.PARAMETRAGE},
        read = {PermissionsRisques.LECTURE, PermissionsRisques.PARAMETRAGE}
)
public class ReglagesRisquesController {

    private final ReglagesRisquesService service;

    @Operation(summary = "Les réglages de la direction", description = "Livrés à la première lecture.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<ReglagesRisquesDto> lire() {
        return ResponseEntity.ok(service.lire());
    }

    @Operation(summary = "Modifier les réglages", description = "Les niveaux du registre suivent aussitôt les nouveaux seuils.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping
    public ResponseEntity<ReglagesRisquesDto> modifier(@RequestBody ReglagesRisquesDto saisie) {
        return ResponseEntity.ok(service.modifier(saisie));
    }
}
