package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.contexte.dto.FiltreEnjeux;
import com.qualiapproche.contexte.enumeration.FormatExport;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.SensInfluence;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;
import com.qualiapproche.contexte.service.ExportService;
import com.qualiapproche.contexte.utils.PermissionsEnjeux;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Les exports du registre et des fiches. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/enjeux")
@Tag(name = "Enjeux — exports")
@RequirePermissions(read = {PermissionsEnjeux.RESTITUTION})
public class ExportController {

    private final ExportService service;

    @Operation(summary = "Exporter le registre filtré",
            description = "XLSX ou PDF ; mêmes filtres que le registre, " + ExportService.LIGNES_MAX + " lignes au plus.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/export")
    public ResponseEntity<byte[]> registre(
            @RequestParam(value = "texte", required = false) String texte,
            @RequestParam(value = "statut", required = false) List<StatutEnjeu> statuts,
            @RequestParam(value = "type", required = false) TypeEnjeu type,
            @RequestParam(value = "categorieId", required = false) UUID categorieId,
            @RequestParam(value = "sens", required = false) SensInfluence sens,
            @RequestParam(value = "priorite", required = false) Priorite priorite,
            @RequestParam(value = "processusId", required = false) UUID processusId,
            @RequestParam(value = "responsableId", required = false) String responsableId,
            @RequestParam(value = "lieClimat", required = false) Boolean lieClimat,
            @RequestParam(value = "revueEnRetard", required = false) Boolean revueEnRetard,
            @RequestParam(value = "archives", defaultValue = "false") boolean archives,
            @RequestParam("format") FormatExport format) {
        return Telechargement.de(service.registre(new FiltreEnjeux(texte, statuts, type, categorieId, sens, priorite,
                processusId, responsableId, lieClimat, revueEnRetard, archives), format));
    }

    @Operation(summary = "La fiche d'un enjeu en PDF, avec son histoire")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}/export")
    public ResponseEntity<byte[]> fiche(@PathVariable("id") UUID id) {
        return Telechargement.de(service.fiche(id));
    }

    @Operation(summary = "Toutes les actions des enjeux, en Excel")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/actions/export")
    public ResponseEntity<byte[]> actions() {
        return Telechargement.de(service.actions());
    }
}
