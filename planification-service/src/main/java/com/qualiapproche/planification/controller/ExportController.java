package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.response.ApiResponse;
import com.qualiapproche.planification.dto.ExportDto;
import com.qualiapproche.planification.dto.ExportSaisie;
import com.qualiapproche.planification.entities.ExportRapport;
import com.qualiapproche.planification.service.ExportService;
import com.qualiapproche.planification.utils.PermissionsPilotage;
import com.qualiapproche.planification.utils.UrlsPilotage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/** L'export du tableau de bord (UC-07) : qui consulte le tableau de bord peut l'exporter. */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsPilotage.RACINE)
@Tag(name = "Pilotage — export")
@RequirePermissions(read = {PermissionsPilotage.LECTURE}, create = {PermissionsPilotage.LECTURE})
public class ExportController {

    private final ExportService service;

    @Operation(summary = "Exporter le tableau de bord",
            description = "La période affichée, en PDF ou en Word ; l'export est archivé, prêt ou en échec avec sa raison.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/processus/{processusId}/exports")
    public ResponseEntity<ExportDto> exporter(@PathVariable("processusId") UUID processusId, @RequestBody ExportSaisie saisie) {
        return ResponseEntity.ok(service.exporter(processusId, saisie));
    }

    @Operation(summary = "Les derniers exports du processus")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/processus/{processusId}/exports")
    public ResponseEntity<ApiResponse<List<ExportDto>>> duProcessus(@PathVariable("processusId") UUID processusId) {
        return ResponseEntity.ok(ApiResponse.success(service.duProcessus(processusId)));
    }

    @Operation(summary = "Relancer un export en échec")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/exports/{id}/relancer")
    public ResponseEntity<ExportDto> relancer(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.relancer(id));
    }

    @Operation(summary = "Télécharger un export prêt")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/exports/{id}/fichier")
    public ResponseEntity<InputStreamResource> telecharger(@PathVariable("id") UUID id) {
        ExportRapport export = service.pret(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(export.getFormat().typeMime()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(export.getNomFichier(), StandardCharsets.UTF_8).build().toString())
                .body(new InputStreamResource(service.contenu(export)));
    }
}
