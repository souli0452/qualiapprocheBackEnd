package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.contexte.dto.TableauDirectionDto;
import com.qualiapproche.contexte.dto.TableauPiloteDto;
import com.qualiapproche.contexte.enumeration.FormatExport;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;
import com.qualiapproche.contexte.service.ExportService;
import com.qualiapproche.contexte.service.TableauDeBordService;
import com.qualiapproche.contexte.utils.PermissionsEnjeux;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Les tableaux de bord des enjeux. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/enjeux/tableaux-de-bord")
@Tag(name = "Enjeux — tableaux de bord")
@RequirePermissions(create = {PermissionsEnjeux.RESTITUTION}, read = {PermissionsEnjeux.LECTURE})
public class TableauDeBordController {

    private final TableauDeBordService service;
    private final ExportService exports;

    @Operation(summary = "Le tableau de bord de la direction", description = "Sur les enjeux que l'appelant peut voir.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/direction")
    public ResponseEntity<TableauDirectionDto> direction(@RequestParam(value = "type", required = false) TypeEnjeu type,
                                                         @RequestParam(value = "categorieId", required = false) UUID categorieId,
                                                         @RequestParam(value = "processusId", required = false) UUID processusId) {
        return ResponseEntity.ok(service.direction(type, categorieId, processusId));
    }

    @Operation(summary = "Le tableau de bord d'un pilote", description = "Sans processusId : celui de l'appelant et ce dont il répond.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/pilote")
    public ResponseEntity<TableauPiloteDto> pilote(@RequestParam(value = "processusId", required = false) UUID processusId,
                                                   @RequestParam(value = "horizon", defaultValue = "30") int horizon) {
        return ResponseEntity.ok(service.pilote(processusId, horizon));
    }

    @Operation(summary = "Exporter le tableau de bord de la direction")
    @PreAuthorize("@perm.canCreate(this)")
    @GetMapping("/direction/export")
    public ResponseEntity<byte[]> exporterDirection(@RequestParam(value = "type", required = false) TypeEnjeu type,
                                                    @RequestParam(value = "categorieId", required = false) UUID categorieId,
                                                    @RequestParam(value = "processusId", required = false) UUID processusId,
                                                    @RequestParam("format") FormatExport format) {
        return Telechargement.de(exports.tableauDirection(type, categorieId, processusId, format));
    }

    @Operation(summary = "Exporter le tableau de bord d'un pilote")
    @PreAuthorize("@perm.canCreate(this)")
    @GetMapping("/pilote/export")
    public ResponseEntity<byte[]> exporterPilote(@RequestParam(value = "processusId", required = false) UUID processusId,
                                                 @RequestParam(value = "horizon", defaultValue = "30") int horizon,
                                                 @RequestParam("format") FormatExport format) {
        return Telechargement.de(exports.tableauPilote(processusId, horizon, format));
    }
}
