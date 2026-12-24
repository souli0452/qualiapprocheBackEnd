package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.CouvertureEnjeuxDto;
import com.qualiapproche.planification.dto.LienContexteDto;
import com.qualiapproche.planification.dto.LienSaisie;
import com.qualiapproche.planification.dto.PreremplissageContexteDto;
import com.qualiapproche.planification.dto.RetraitLienSaisie;
import com.qualiapproche.planification.enumeration.TypeContexte;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.service.LienContexteService;
import com.qualiapproche.planification.utils.PermissionsRisques;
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

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/liens-contexte")
@Tag(name = "Risques — liens avec le contexte")
@RequirePermissions(
        create = {PermissionsRisques.GESTION},
        update = {PermissionsRisques.GESTION},
        read = {PermissionsRisques.LECTURE, PermissionsRisques.GESTION}
)
public class LienContexteController {

    private final LienContexteService service;

    @Operation(summary = "Les enjeux et parties intéressées liés à un risque ou à une opportunité")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<List<LienContexteDto>> liens(@RequestParam TypeElementRO elementType,
                                                       @RequestParam UUID elementId) {
        return ResponseEntity.ok(service.liens(elementType, elementId));
    }

    @Operation(summary = "Lier un risque ou une opportunité à son contexte",
            description = "La justification est obligatoire ; 409 si le lien existe déjà.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping
    public ResponseEntity<LienContexteDto> lier(@RequestBody LienSaisie saisie) {
        return ResponseEntity.ok(service.lier(saisie));
    }

    @Operation(summary = "Retirer un lien", description = "Il devient obsolète et se conserve ; la justification est obligatoire.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/retrait")
    public ResponseEntity<LienContexteDto> retirer(@PathVariable UUID id, @RequestBody RetraitLienSaisie saisie) {
        return ResponseEntity.ok(service.retirer(id, saisie));
    }

    @Operation(summary = "Les enjeux couverts, ou non, par un risque ou une opportunité")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/couverture/enjeux")
    public ResponseEntity<CouvertureEnjeuxDto> couvertureEnjeux() {
        return ResponseEntity.ok(service.couvertureEnjeux());
    }

    @Operation(summary = "Préremplir une fiche depuis un enjeu ou une partie intéressée",
            description = "Rien n'est créé. Pour un enjeu, son orientation propose un risque ou une opportunité.")
    @PreAuthorize("@perm.canCreate(this)")
    @GetMapping("/preremplissage/{typeContexte}/{idExterne}")
    public ResponseEntity<PreremplissageContexteDto> preremplir(
            @PathVariable TypeContexte typeContexte,
            @PathVariable String idExterne,
            @RequestParam(required = false) TypeElementRO elementType) {
        return ResponseEntity.ok(service.preremplir(typeContexte, idExterne, elementType));
    }
}
