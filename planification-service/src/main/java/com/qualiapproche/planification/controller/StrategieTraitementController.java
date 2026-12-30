package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.entities.StrategieTraitement;
import com.qualiapproche.planification.service.StrategieTraitementService;
import com.qualiapproche.planification.utils.PermissionsRisques;
import com.qualiapproche.planification.utils.UrlsRisques;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Les stratégies de traitement des risques (ISO 31000 §6.5.2). Se lisent avec le module, se
 * paramètrent avec {@code RSK_CONFIG}.
 */
@RestController
@RequestMapping(UrlsRisques.REGLAGES + "/strategies")
@Tag(name = "Risques — stratégies de traitement")
@RequirePermissions(
        create = {PermissionsRisques.PARAMETRAGE},
        update = {PermissionsRisques.PARAMETRAGE},
        read = {PermissionsRisques.LECTURE, PermissionsRisques.PARAMETRAGE},
        delete = {PermissionsRisques.PARAMETRAGE}
)
public class StrategieTraitementController extends ParametrageSimpleController<StrategieTraitement> {

    private final StrategieTraitementService service;

    public StrategieTraitementController(StrategieTraitementService service) {
        this.service = service;
    }

    @Override
    protected StrategieTraitementService service() {
        return service;
    }
}
