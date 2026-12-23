package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.parametrage.ParametrageParDirection;
import com.qualiapproche.common.parametrage.ParametrageParDirectionController;
import com.qualiapproche.planification.dto.TypeAlerteDto;
import com.qualiapproche.planification.service.TypeAlerteService;
import com.qualiapproche.planification.utils.PermissionsPilotage;
import com.qualiapproche.planification.utils.UrlsPilotage;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Une règle d'alerte (AL-01 à AL-09) : le seuil qui la déclenche et le niveau qu'elle porte.
 *
 * <p>Se lit avec le pilotage, se paramètre avec {@code pilotage-config}.</p>
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsPilotage.TYPES_ALERTE)
@Tag(name = "Pilotage — paramétrage")
@RequirePermissions(
        create = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION},
        update = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION},
        read = {PermissionsPilotage.LECTURE, PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_LECTURE},
        delete = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION}
)
public class TypeAlerteController extends ParametrageParDirectionController<TypeAlerteDto> {

    private final TypeAlerteService service;

    @Override
    protected ParametrageParDirection<?, TypeAlerteDto> service() {
        return service;
    }
}
