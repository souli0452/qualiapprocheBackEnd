package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.entities.ParametresReevaluation;
import com.qualiapproche.planification.entities.RegleNotification;
import com.qualiapproche.planification.service.ParametresReevaluationService;
import com.qualiapproche.planification.service.RegleNotificationService;
import com.qualiapproche.planification.utils.PermissionsRisques;
import com.qualiapproche.planification.utils.UrlsRisques;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Les règles de notification du module Risques (réévaluation, retards, KRI, remontées…).
 * Se lisent avec le module, se paramètrent avec {@code RSK_CONFIG}. Même modèle que le
 * paramétrage des notifications du module Audit.
 */
@RestController
@RequestMapping(UrlsRisques.REGLAGES + "/notifications")
@Tag(name = "Risques — règles de notification")
@RequirePermissions(
        create = {PermissionsRisques.PARAMETRAGE},
        update = {PermissionsRisques.PARAMETRAGE},
        read = {PermissionsRisques.LECTURE, PermissionsRisques.PARAMETRAGE},
        delete = {PermissionsRisques.PARAMETRAGE}
)
public class RegleNotificationController extends ParametrageSimpleController<RegleNotification> {

    private final RegleNotificationService service;
    private final ParametresReevaluationService reevaluation;

    public RegleNotificationController(RegleNotificationService service, ParametresReevaluationService reevaluation) {
        this.service = service;
        this.reevaluation = reevaluation;
    }

    @Override
    protected RegleNotificationService service() {
        return service;
    }

    @Operation(summary = "Les paramètres de suivi et réévaluation",
            description = "Période d'observation avant réévaluation (jours) et seuil d'alerte sur les réévaluations répétées sans succès.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/parametres")
    public ResponseEntity<ParametresReevaluation> parametres() {
        return ResponseEntity.ok(reevaluation.lire());
    }

    @Operation(summary = "Enregistrer les paramètres de suivi et réévaluation")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/parametres")
    public ResponseEntity<ParametresReevaluation> enregistrerParametres(
            @RequestBody ParametresReevaluation saisie) {
        return ResponseEntity.ok(reevaluation.enregistrer(saisie));
    }
}
