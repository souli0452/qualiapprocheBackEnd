package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.entities.ReglagesOpportunites;
import com.qualiapproche.planification.service.ReglagesOpportunitesService;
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

/**
 * Les critères des opportunités (écrans d'évaluation : Potentiel, Faisabilité, Intérêt
 * stratégique ; seuils de priorité). Se lisent avec le module, se paramètrent avec
 * {@code RSK_CONFIG}.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsRisques.REGLAGES + "/opportunites")
@Tag(name = "Risques — critères des opportunités")
@RequirePermissions(
        update = {PermissionsRisques.PARAMETRAGE},
        read = {PermissionsRisques.LECTURE, PermissionsRisques.PARAMETRAGE}
)
public class ReglagesOpportunitesController {

    private final ReglagesOpportunitesService service;

    @Operation(summary = "Les critères des opportunités",
            description = "Libellés des niveaux des trois échelles et seuils de priorité (score = potentiel × faisabilité).")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<ReglagesOpportunites> lire() {
        return ResponseEntity.ok(service.lire());
    }

    @Operation(summary = "Enregistrer les critères des opportunités")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping
    public ResponseEntity<ReglagesOpportunites> enregistrer(@RequestBody ReglagesOpportunites saisie) {
        return ResponseEntity.ok(service.enregistrer(saisie));
    }
}
