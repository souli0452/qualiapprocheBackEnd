package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.response.ApiResponse;
import com.qualiapproche.planification.dto.AlerteDto;
import com.qualiapproche.planification.service.AlerteService;
import com.qualiapproche.planification.utils.PermissionsPilotage;
import com.qualiapproche.planification.utils.UrlsPilotage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Les alertes de pilotage (UC-16) : zone Z3 et fenêtre « Notifications du pilotage ». */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsPilotage.RACINE)
@Tag(name = "Pilotage — alertes")
@RequirePermissions(
        read = {PermissionsPilotage.LECTURE},
        update = {PermissionsPilotage.SAISIE, PermissionsPilotage.VALIDATION, PermissionsPilotage.PARAMETRAGE}
)
public class AlerteController {

    private final AlerteService service;

    @Operation(summary = "Les alertes du processus",
            description = "Les actives, de la plus grave à la moins grave, au plus le nombre des réglages ; toutes=true : actives et traitées.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/processus/{processusId}/alertes")
    public ResponseEntity<ApiResponse<List<AlerteDto>>> duProcessus(@PathVariable("processusId") UUID processusId,
                                                                    @RequestParam(value = "toutes", defaultValue = "false") boolean toutes) {
        return ResponseEntity.ok(ApiResponse.success(service.duProcessus(processusId, toutes)));
    }

    @Operation(summary = "Traiter une alerte", description = "Vue et prise en charge ; elle se lève d'elle-même quand sa condition disparaît.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/alertes/{id}/traiter")
    public ResponseEntity<AlerteDto> traiter(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.traiter(id));
    }
}
