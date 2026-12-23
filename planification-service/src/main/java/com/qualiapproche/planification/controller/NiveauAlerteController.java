package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.parametrage.ParametrageParDirection;
import com.qualiapproche.common.parametrage.ParametrageParDirectionController;
import com.qualiapproche.planification.dto.NiveauAlerteDto;
import com.qualiapproche.planification.service.NiveauAlerteService;
import com.qualiapproche.planification.utils.PermissionsPilotage;
import com.qualiapproche.planification.utils.UrlsPilotage;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Un niveau de gravité d'alerte (Critique, Élevé, Moyen, Info) : son rang et ses canaux de notification.
 *
 * <p>Se lit avec le pilotage, se paramètre avec {@code pilotage-config}.</p>
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsPilotage.NIVEAUX_ALERTE)
@Tag(name = "Pilotage — paramétrage")
@RequirePermissions(
        create = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION},
        update = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION},
        read = {PermissionsPilotage.LECTURE, PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_LECTURE},
        delete = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION}
)
public class NiveauAlerteController extends ParametrageParDirectionController<NiveauAlerteDto> {

    private final NiveauAlerteService service;

    @Override
    protected ParametrageParDirection<?, NiveauAlerteDto> service() {
        return service;
    }
}
