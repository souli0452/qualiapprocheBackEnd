package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.PerimetreDto;
import com.qualiapproche.planification.dto.PerimetreSaisie;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Les périmètres d'analyse (ISO 31000 §6.3.2) : se lisent avec le registre, se paramètrent avec {@code RSK_CONFIG}. */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsRisques.RISQUES + "/perimetres")
@Tag(name = "Risques — périmètres d'analyse")
@RequirePermissions(
        create = {PermissionsRisques.PARAMETRAGE},
        update = {PermissionsRisques.PARAMETRAGE},
        delete = {PermissionsRisques.PARAMETRAGE},
        read = {PermissionsRisques.LECTURE, PermissionsRisques.PARAMETRAGE}
)
public class PerimetreController {

    private final PerimetreService service;

    @Operation(summary = "Les périmètres d'analyse", description = "Paginés ; « actives » ne retient que ceux proposés au select.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<Page<PerimetreDto>> lister(
            @Parameter(description = "Vrai : seulement les périmètres actifs, pour une liste de choix.")
            @RequestParam(value = "actives", required = false) Boolean actives,
            @Parameter(description = "Seulement les périmètres d'un niveau (une sous-catégorie de risques).")
            @RequestParam(value = "niveauId", required = false) UUID niveauId,
            @Parameter(description = "Recherche libre sur le libellé, les inclusions et les exclusions.")
            @RequestParam(value = "recherche", required = false) String recherche,
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(service.lister(actives, niveauId, recherche, pageable));
    }

    @Operation(summary = "Créer un périmètre d'analyse")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping
    public ResponseEntity<PerimetreDto> creer(@RequestBody PerimetreSaisie saisie) {
        return ResponseEntity.ok(service.creer(saisie));
    }

    @Operation(summary = "Modifier un périmètre d'analyse")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/{id}")
    public ResponseEntity<PerimetreDto> modifier(@PathVariable("id") UUID id, @RequestBody PerimetreSaisie saisie) {
        return ResponseEntity.ok(service.modifier(id, saisie));
    }

    @Operation(summary = "Retirer un périmètre du select (ou le remettre)",
            description = "Les fiches qui le portent le gardent.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PatchMapping("/{id}/actif")
    public ResponseEntity<PerimetreDto> changerActif(@PathVariable("id") UUID id,
                                                     @RequestParam("actif") boolean actif) {
        return ResponseEntity.ok(service.changerActif(id, actif));
    }
}
