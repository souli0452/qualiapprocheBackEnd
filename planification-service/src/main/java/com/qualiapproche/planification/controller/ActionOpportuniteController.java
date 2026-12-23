package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.service.ActionOpportuniteService;
import com.qualiapproche.planification.service.PiecesDesActions;
import com.qualiapproche.planification.utils.PermissionsRisques;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Les actions qui concrétisent une opportunité. */
@RestController
@RequestMapping("/api/v1/opportunites")
@Tag(name = "Opportunités — actions")
@RequirePermissions(
        create = {PermissionsRisques.TRAITEMENT, PermissionsRisques.GESTION},
        update = {PermissionsRisques.TRAITEMENT, PermissionsRisques.GESTION},
        delete = {PermissionsRisques.TRAITEMENT, PermissionsRisques.GESTION},
        read = {PermissionsRisques.LECTURE, PermissionsRisques.GESTION}
)
public class ActionOpportuniteController extends AbstractActionsController {

    public ActionOpportuniteController(ActionOpportuniteService service, PiecesDesActions pieces) {
        super(service, pieces);
    }
}
