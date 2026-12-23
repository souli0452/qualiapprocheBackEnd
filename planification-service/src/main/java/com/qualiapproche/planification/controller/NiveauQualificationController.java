package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.parametrage.ParametrageParDirection;
import com.qualiapproche.common.parametrage.ParametrageParDirectionController;
import com.qualiapproche.planification.dto.NiveauQualificationDto;
import com.qualiapproche.planification.service.NiveauQualificationService;
import com.qualiapproche.planification.utils.PermissionsPilotage;
import com.qualiapproche.planification.utils.UrlsPilotage;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Un statut d'indicateur ou d'objectif (Atteint, Vigilance, Non atteint, Non renseigné) et ce qu'il vaut dans l'indice.
 *
 * <p>Se lit avec le pilotage, se paramètre avec {@code pilotage-config}.</p>
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsPilotage.NIVEAUX_QUALIFICATION)
@Tag(name = "Pilotage — paramétrage")
@RequirePermissions(
        create = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION},
        update = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION},
        read = {PermissionsPilotage.LECTURE, PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_LECTURE},
        delete = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION}
)
public class NiveauQualificationController extends ParametrageParDirectionController<NiveauQualificationDto> {

    private final NiveauQualificationService service;

    @Override
    protected ParametrageParDirection<?, NiveauQualificationDto> service() {
        return service;
    }
}
