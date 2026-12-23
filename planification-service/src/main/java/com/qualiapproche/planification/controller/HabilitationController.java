package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.response.ApiResponse;
import com.qualiapproche.planification.dto.ClotureSaisie;
import com.qualiapproche.planification.dto.HabilitationDto;
import com.qualiapproche.planification.dto.NominationSaisie;
import com.qualiapproche.planification.dto.RemplacementSaisie;
import com.qualiapproche.planification.service.HabilitationService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Configurations › Pilotage › Habilitations aux processus (UC-20) : se lisent avec le pilotage,
 * se gèrent avec {@code pilotage-config}.
 *
 * <p>La liste est enveloppée à la main : {@code GlobalResponseHandler} paginerait d'office une
 * réponse de type {@code List}.</p>
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsPilotage.HABILITATIONS)
@Tag(name = "Pilotage — paramétrage")
@RequirePermissions(
        create = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION},
        update = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION},
        read = {PermissionsPilotage.LECTURE, PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_LECTURE}
)
public class HabilitationController {

    private final HabilitationService service;

    @Operation(summary = "Pilotes et copilotes nommés",
            description = "De toute la direction, ou d'un processus. Par défaut les seules habilitations en cours ; "
                    + "enCours=false y ajoute l'historique.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<ApiResponse<List<HabilitationDto>>> lister(
            @RequestParam(value = "structureId", required = false) UUID structureId,
            @RequestParam(value = "enCours", defaultValue = "true") boolean enCours) {
        return ResponseEntity.ok(ApiResponse.success(service.lister(structureId, enCours)));
    }

    @Operation(summary = "Nommer un pilote ou un copilote",
            description = "Prend effet le jour même. 409 si la personne est déjà nommée sur le processus, "
                    + "ou s'il a déjà un pilote : passer alors par le remplacement.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping
    public ResponseEntity<HabilitationDto> nommer(@RequestBody NominationSaisie saisie) {
        return ResponseEntity.ok(service.nommer(saisie));
    }

    @Operation(summary = "Remplacer le pilote d'un processus",
            description = "Clôt l'ancien pilote et nomme le nouveau dans la même transaction : le processus n'est jamais "
                    + "sans pilote, ni avec deux.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/processus/{structureId}/remplacer-pilote")
    public ResponseEntity<HabilitationDto> remplacerLePilote(@PathVariable("structureId") UUID structureId,
                                                             @RequestBody RemplacementSaisie saisie) {
        return ResponseEntity.ok(service.remplacerLePilote(structureId, saisie));
    }

    @Operation(summary = "Clore une habilitation",
            description = "Départ, erreur de saisie ou autre motif. L'habilitation reste dans l'historique.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/cloturer")
    public ResponseEntity<HabilitationDto> clore(@PathVariable("id") UUID id, @RequestBody ClotureSaisie saisie) {
        return ResponseEntity.ok(service.clore(id, saisie));
    }
}
