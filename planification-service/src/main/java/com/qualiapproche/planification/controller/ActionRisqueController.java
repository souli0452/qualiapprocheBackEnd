package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.service.ActionRisqueService;
import com.qualiapproche.planification.service.PiecesDesActions;
import com.qualiapproche.planification.utils.PermissionsRisques;
import com.qualiapproche.planification.utils.UrlsRisques;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Les actions du plan de traitement d'un risque. */
@RestController
@RequestMapping(UrlsRisques.RISQUES)
@Tag(name = "Risques — actions")
@RequirePermissions(
        create = {PermissionsRisques.TRAITEMENT, PermissionsRisques.GESTION},
        update = {PermissionsRisques.TRAITEMENT, PermissionsRisques.GESTION},
        delete = {PermissionsRisques.TRAITEMENT, PermissionsRisques.GESTION},
        read = {PermissionsRisques.LECTURE, PermissionsRisques.GESTION}
)
public class ActionRisqueController extends AbstractActionsController {

    public ActionRisqueController(ActionRisqueService service, PiecesDesActions pieces) {
        super(service, pieces);
    }
}
