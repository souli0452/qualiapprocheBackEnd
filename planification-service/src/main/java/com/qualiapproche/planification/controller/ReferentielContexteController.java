package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.BasculeSaisie;
import com.qualiapproche.planification.dto.EnjeuRefDto;
import com.qualiapproche.planification.dto.ExigencePIRefDto;
import com.qualiapproche.planification.dto.ImportPartiesSaisie;
import com.qualiapproche.planification.dto.PartieInteresseeRefDto;
import com.qualiapproche.planification.dto.SourceReferentielDto;
import com.qualiapproche.planification.service.SynchronisationContexteService;
import com.qualiapproche.planification.utils.PermissionsRisques;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/referentiel-contexte")
@Tag(name = "Risques — référentiels de contexte synchronisés")
@RequirePermissions(
        create = {PermissionsRisques.PARAMETRAGE},
        update = {PermissionsRisques.PARAMETRAGE},
        read = {PermissionsRisques.LECTURE, PermissionsRisques.GESTION, PermissionsRisques.PARAMETRAGE}
)
public class ReferentielContexteController {

    private final SynchronisationContexteService service;

    @Operation(summary = "Les enjeux qu'un risque peut citer",
            description = "Ceux que le module Enjeux a validés et qui ne sont pas archivés. La liste suit ce module d'elle-même.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/enjeux")
    public ResponseEntity<List<EnjeuRefDto>> enjeux() {
        return ResponseEntity.ok(service.enjeuxCaches().stream().map(EnjeuRefDto::de).toList());
    }

    @Operation(summary = "Les parties intéressées connues")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/parties-interessees")
    public ResponseEntity<List<PartieInteresseeRefDto>> parties() {
        return ResponseEntity.ok(service.partiesCachees().stream().map(PartieInteresseeRefDto::de).toList());
    }

    @Operation(summary = "Les exigences des parties intéressées")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/exigences")
    public ResponseEntity<List<ExigencePIRefDto>> exigences() {
        return ResponseEntity.ok(service.exigencesCachees().stream().map(ExigencePIRefDto::de).toList());
    }

    @Operation(summary = "Importer les parties intéressées",
            description = "Provisoire, en attendant leur module. La liste importée remplace la précédente.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/transitoire/parties-interessees/import")
    public ResponseEntity<List<PartieInteresseeRefDto>> importerParties(@RequestBody ImportPartiesSaisie saisie) {
        return ResponseEntity.ok(service.importerParties(saisie).stream().map(PartieInteresseeRefDto::de).toList());
    }

    @Operation(summary = "Relire les enjeux du module Enjeux", description = "En secours : la liste se met à jour seule.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/enjeux/synchronisation")
    public ResponseEntity<List<EnjeuRefDto>> synchroniserEnjeux() {
        return ResponseEntity.ok(service.synchroniserEnjeux().stream().map(EnjeuRefDto::de).toList());
    }

    @Operation(summary = "Relire les parties intéressées depuis leur source")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/parties-interessees/synchronisation")
    public ResponseEntity<List<PartieInteresseeRefDto>> synchroniserParties() {
        return ResponseEntity.ok(service.synchroniserParties().stream().map(PartieInteresseeRefDto::de).toList());
    }

    @Operation(summary = "La source des parties intéressées")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/parties-interessees/source")
    public ResponseEntity<SourceReferentielDto> sourceParties() {
        return ResponseEntity.ok(service.sourceParties());
    }

    @Operation(summary = "Changer la source des parties intéressées", description = "Les liens existants sont conservés.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/parties-interessees/bascule")
    public ResponseEntity<SourceReferentielDto> basculerParties(@RequestBody BasculeSaisie saisie) {
        return ResponseEntity.ok(service.basculerParties(saisie));
    }
}
