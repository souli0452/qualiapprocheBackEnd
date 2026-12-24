package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.contexte.dto.AxeClimatDto;
import com.qualiapproche.contexte.dto.ClimatDto;
import com.qualiapproche.contexte.dto.ClimatSaisie;
import com.qualiapproche.contexte.dto.DeclarationClimatDto;
import com.qualiapproche.contexte.dto.ExempleClimatDto;
import com.qualiapproche.contexte.dto.MotifSaisie;
import com.qualiapproche.contexte.enumeration.AxeClimat;
import com.qualiapproche.contexte.service.ClimatService;
import com.qualiapproche.contexte.utils.PermissionsEnjeux;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** La déclaration sur le changement climatique (ISO 9001 §4.1). */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/enjeux/climat")
@Tag(name = "Enjeux — changement climatique")
@RequirePermissions(
        create = {PermissionsEnjeux.SOUMISSION},
        update = {PermissionsEnjeux.ARBITRAGE},
        read = {PermissionsEnjeux.LECTURE}
)
public class ClimatController {

    private final ClimatService service;

    @Operation(summary = "La déclaration en vigueur et celle qui se prépare")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<ClimatDto> lire() {
        return ResponseEntity.ok(service.lire());
    }

    @Operation(summary = "Toutes les déclarations, la dernière d'abord")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/historique")
    public ResponseEntity<List<DeclarationClimatDto>> historique() {
        return ResponseEntity.ok(service.historique());
    }

    @Operation(summary = "Les huit axes à examiner")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/axes")
    public ResponseEntity<List<AxeClimatDto>> axes() {
        return ResponseEntity.ok(Arrays.stream(AxeClimat.values()).map(a -> new AxeClimatDto(a, a.libelle(), a.exemples())).toList());
    }

    @Operation(summary = "Des exemples par secteur, à copier et à adapter")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/exemples")
    public ResponseEntity<List<ExempleClimatDto>> exemples() {
        return ResponseEntity.ok(service.exemples());
    }

    @Operation(summary = "Lire une déclaration climat")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{declarationId}")
    public ResponseEntity<DeclarationClimatDto> detail(@PathVariable("declarationId") UUID declarationId) {
        return ResponseEntity.ok(service.detail(declarationId));
    }

    @Operation(summary = "Enregistrer le brouillon", description = "La déclaration entière est attendue ; elle est créée au premier enregistrement.")
    @PreAuthorize("@perm.canCreate(this)")
    @PutMapping
    public ResponseEntity<DeclarationClimatDto> enregistrer(@RequestBody ClimatSaisie saisie) {
        return ResponseEntity.ok(service.enregistrer(saisie));
    }

    @Operation(summary = "Soumettre à la direction")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/{declarationId}/soumission")
    public ResponseEntity<DeclarationClimatDto> soumettre(@PathVariable("declarationId") UUID declarationId) {
        return ResponseEntity.ok(service.soumettre(declarationId));
    }

    @Operation(summary = "Valider la déclaration", description = "Elle remplace celle en vigueur.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{declarationId}/validation")
    public ResponseEntity<DeclarationClimatDto> valider(@PathVariable("declarationId") UUID declarationId) {
        return ResponseEntity.ok(service.valider(declarationId));
    }

    @Operation(summary = "Retourner la déclaration à son auteur", description = "Le motif est obligatoire.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{declarationId}/retour")
    public ResponseEntity<DeclarationClimatDto> retourner(@PathVariable("declarationId") UUID declarationId,
                                                          @RequestBody MotifSaisie saisie) {
        return ResponseEntity.ok(service.retourner(declarationId, saisie.motif()));
    }
}
