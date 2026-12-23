package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.RapportDto;
import com.qualiapproche.planification.dto.RapportSaisie;
import com.qualiapproche.planification.entities.RapportRisques;
import com.qualiapproche.planification.service.RapportsRisquesService;
import com.qualiapproche.planification.utils.PermissionsRisques;
import com.qualiapproche.planification.utils.UrlsRisques;
import com.qualiapproche.storage.ModeleDeDocument;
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

/** Les rapports du module (UC-19 à UC-21) : réservés à {@code RSK_REPORT}. */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsRisques.RISQUES + "/rapports")
@Tag(name = "Risques — rapports")
@RequirePermissions(create = {PermissionsRisques.RAPPORT}, read = {PermissionsRisques.RAPPORT})
public class RapportsRisquesController {

    private final RapportsRisquesService service;

    @Operation(summary = "Le catalogue des rapports", description = "Disponibles selon les fonctionnalités actives.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/catalogue")
    public ResponseEntity<List<RapportsRisquesService.CatalogueDto>> catalogue() {
        return ResponseEntity.ok(service.catalogue());
    }

    @Operation(summary = "Aperçu d'un rapport", description = "Le document tel que le fichier le contiendra.")
    @PreAuthorize("@perm.canRead(this)")
    @PostMapping("/apercu")
    public ResponseEntity<ModeleDeDocument> apercu(@RequestBody RapportSaisie saisie) {
        return ResponseEntity.ok(service.apercu(saisie));
    }

    @Operation(summary = "Éditer un rapport", description = "PDF, Word ou Excel ; le fichier est horodaté et archivé.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping
    public ResponseEntity<RapportDto> editer(@RequestBody RapportSaisie saisie) {
        return ResponseEntity.ok(service.editer(saisie));
    }

    @Operation(summary = "Les derniers rapports édités")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<List<RapportDto>> derniers() {
        return ResponseEntity.ok(service.derniers());
    }

    @Operation(summary = "Télécharger un rapport prêt")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}/fichier")
    public ResponseEntity<InputStreamResource> telecharger(@PathVariable("id") UUID id) {
        RapportRisques rapport = service.pret(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(rapport.getFormat().typeMime()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(rapport.getNomFichier(), StandardCharsets.UTF_8).build().toString())
                .body(new InputStreamResource(service.contenu(rapport)));
    }
}
