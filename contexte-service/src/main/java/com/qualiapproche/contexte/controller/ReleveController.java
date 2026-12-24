package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.contexte.dto.PreuveDto;
import com.qualiapproche.contexte.dto.ReleveDto;
import com.qualiapproche.contexte.dto.ReleveSaisie;
import com.qualiapproche.contexte.service.Preuves;
import com.qualiapproche.contexte.service.ReleveService;
import com.qualiapproche.contexte.utils.PermissionsEnjeux;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/** Les relevés de surveillance d'un enjeu. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/enjeux/{id}/releves")
@Tag(name = "Enjeux — surveillance")
@RequirePermissions(create = {PermissionsEnjeux.SUIVI}, read = {PermissionsEnjeux.LECTURE})
public class ReleveController {

    private final ReleveService service;
    private final Preuves preuves;

    @Operation(summary = "Les relevés de surveillance d'un enjeu", description = "Du plus récent au plus ancien.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<List<ReleveDto>> liste(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.liste(id));
    }

    @Operation(summary = "Ajouter un relevé", description = "« Changement significatif » ouvre une revue de l'enjeu.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<ReleveDto> enregistrer(@PathVariable("id") UUID id, @RequestBody ReleveSaisie saisie) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.enregistrer(id, saisie));
    }

    @Operation(summary = "Joindre une pièce à un relevé", description = "PDF, DOCX, XLSX, PPTX, PNG ou JPG, 20 Mo au plus.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping(value = "/{releveId}/pieces", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<PreuveDto> joindre(@PathVariable("id") UUID id, @PathVariable("releveId") UUID releveId,
                                             @RequestPart("fichier") MultipartFile fichier) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.joindre(id, releveId, fichier));
    }

    @Operation(summary = "Télécharger la pièce d'un relevé")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{releveId}/pieces/{pieceId}")
    public ResponseEntity<InputStreamResource> telecharger(@PathVariable("id") UUID id, @PathVariable("releveId") UUID releveId,
                                                           @PathVariable("pieceId") UUID pieceId) {
        return Telechargement.de(service.piece(id, releveId, pieceId), preuves);
    }
}
