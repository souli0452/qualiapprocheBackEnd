package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.parametrage.ParametrageParDirection;
import com.qualiapproche.common.parametrage.ParametrageParDirectionController;
import com.qualiapproche.planification.dto.TypeObjectifDto;
import com.qualiapproche.planification.service.TypeObjectifService;
import com.qualiapproche.planification.utils.PermissionsPilotage;
import com.qualiapproche.planification.utils.UrlsPilotage;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Un type d'objectif : stratégique, opérationnel… Liste « Type » du formulaire objectif.
 *
 * <p>Se lit avec le pilotage, se paramètre avec {@code pilotage-config}.</p>
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsPilotage.TYPES_OBJECTIF)
@Tag(name = "Pilotage — paramétrage")
@RequirePermissions(
        create = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION},
        update = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION},
        read = {PermissionsPilotage.LECTURE, PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_LECTURE},
        delete = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION}
)
public class TypeObjectifController extends ParametrageParDirectionController<TypeObjectifDto> {

    private final TypeObjectifService service;

    @Override
    protected ParametrageParDirection<?, TypeObjectifDto> service() {
        return service;
    }
}
