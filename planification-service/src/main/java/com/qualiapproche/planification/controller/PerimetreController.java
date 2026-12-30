package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.PerimetreDto;
import com.qualiapproche.planification.dto.PerimetreSaisie;
import com.qualiapproche.planification.enumeration.StatutPerimetre;
import com.qualiapproche.planification.service.PerimetreService;
import com.qualiapproche.planification.utils.PermissionsRisques;
import com.qualiapproche.planification.utils.UrlsRisques;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Les périmètres d'analyse (ISO 31000 §6.3.2) : le cycle de vie se gère avec {@code RSK_MANAGE}
 * (PA-01), la lecture avec {@code RSK_READ}.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsRisques.RISQUES + "/perimetres")
@Tag(name = "Risques — périmètres d'analyse")
@RequirePermissions(
        create = {PermissionsRisques.GESTION},
        update = {PermissionsRisques.GESTION},
        delete = {PermissionsRisques.GESTION},
        read = {PermissionsRisques.LECTURE, PermissionsRisques.GESTION}
)
public class PerimetreController {

    private final PerimetreService service;

    @Operation(summary = "Les périmètres d'analyse", description = "Paginés ; « statut » ne retient que ceux d'un état du cycle de vie.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<Page<PerimetreDto>> lister(
            @Parameter(description = "EN_PREPARATION, ACTIF ou CLOS ; ACTIF pour une liste de choix.")
            @RequestParam(value = "statut", required = false) StatutPerimetre statut,
            @Parameter(description = "Seulement les périmètres d'un niveau (une sous-catégorie de risques).")
            @RequestParam(value = "niveauId", required = false) UUID niveauId,
            @Parameter(description = "Recherche libre sur le libellé, les inclusions et les exclusions.")
            @RequestParam(value = "recherche", required = false) String recherche,
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(service.lister(statut, niveauId, recherche, pageable));
    }

    @Operation(summary = "Le périmètre d'analyse")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}")
    public ResponseEntity<PerimetreDto> lire(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.lire(id));
    }

    @Operation(summary = "Créer un périmètre d'analyse",
            description = "Référence attribuée par le système ; il naît « En préparation ».")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping
    public ResponseEntity<PerimetreDto> creer(@RequestBody PerimetreSaisie saisie) {
        return ResponseEntity.ok(service.creer(saisie));
    }

    @Operation(summary = "Modifier un périmètre d'analyse", description = "Ni la référence ni le statut ne changent ici.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/{id}")
    public ResponseEntity<PerimetreDto> modifier(@PathVariable("id") UUID id, @RequestBody PerimetreSaisie saisie) {
        return ResponseEntity.ok(service.modifier(id, saisie));
    }

    @Operation(summary = "Activer un périmètre", description = "Il devient proposable sur les fiches risque.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/activer")
    public ResponseEntity<PerimetreDto> activer(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.activer(id));
    }

    @Operation(summary = "Clore un périmètre", description = "Il ne se propose plus ; les risques qui le portent gardent le lien.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/clore")
    public ResponseEntity<PerimetreDto> clore(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.clore(id));
    }
}
