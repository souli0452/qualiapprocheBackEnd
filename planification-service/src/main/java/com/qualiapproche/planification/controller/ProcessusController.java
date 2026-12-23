package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.response.ApiResponse;
import com.qualiapproche.planification.dto.EquipeDuProcessusDto;
import com.qualiapproche.planification.dto.ProcessusPiloteDto;
import com.qualiapproche.planification.service.ProcessusService;
import com.qualiapproche.planification.utils.PermissionsPilotage;
import com.qualiapproche.planification.utils.UrlsPilotage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** L'entrée de l'espace de pilotage : le choix du processus (UC-01). */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsPilotage.PROCESSUS)
@Tag(name = "Pilotage — processus")
@RequirePermissions(read = {PermissionsPilotage.LECTURE})
public class ProcessusController {

    private final ProcessusService service;

    @Operation(summary = "Les processus que je peux ouvrir",
            description = "Vide : aucun processus n'est attribué à l'utilisateur. Un seul : l'écran ouvre directement son tableau de bord.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<ApiResponse<List<ProcessusPiloteDto>>> mesProcessus() {
        return ResponseEntity.ok(ApiResponse.success(service.mesProcessus()));
    }

    @Operation(summary = "Pilotes et copilotes d'un processus", description = "Le bandeau d'identification (Z1).")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}/equipe")
    public ResponseEntity<EquipeDuProcessusDto> equipe(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.equipe(id));
    }
}
