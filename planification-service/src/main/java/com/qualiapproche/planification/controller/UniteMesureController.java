package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.parametrage.ParametrageParDirection;
import com.qualiapproche.common.parametrage.ParametrageParDirectionController;
import com.qualiapproche.planification.dto.UniteMesureDto;
import com.qualiapproche.planification.service.UniteMesureService;
import com.qualiapproche.planification.utils.PermissionsPilotage;
import com.qualiapproche.planification.utils.UrlsPilotage;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Une unité de mesure d'indicateur (%, h…) : son symbole, sa précision et les bornes de la saisie.
 *
 * <p>Se lit avec le pilotage, se paramètre avec {@code pilotage-config}.</p>
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsPilotage.UNITES_MESURE)
@Tag(name = "Pilotage — paramétrage")
@RequirePermissions(
        create = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION},
        update = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION},
        read = {PermissionsPilotage.LECTURE, PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_LECTURE},
        delete = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION}
)
public class UniteMesureController extends ParametrageParDirectionController<UniteMesureDto> {

    private final UniteMesureService service;

    @Override
    protected ParametrageParDirection<?, UniteMesureDto> service() {
        return service;
    }
}
