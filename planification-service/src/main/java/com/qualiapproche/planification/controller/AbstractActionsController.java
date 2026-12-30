package com.qualiapproche.planification.controller;

import com.qualiapproche.planification.dto.ActionDuRegistreDto;
import com.qualiapproche.planification.dto.ActionDuRegistreSaisie;
import com.qualiapproche.planification.dto.AnnulationActionSaisie;
import com.qualiapproche.planification.dto.PieceDto;
import com.qualiapproche.planification.dto.ResponsableActionSaisie;
import com.qualiapproche.planification.entities.PieceDAction;
import com.qualiapproche.planification.service.AbstractActionsDuRegistreService;
import com.qualiapproche.planification.service.PiecesDesActions;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * Les points d'entrée des actions, les mêmes sous un risque et sous une opportunité. Le responsable
 * d'une action y joint ses pièces avec le seul droit de lecture : le service vérifie qu'elle est la sienne.
 */
@RequiredArgsConstructor
public abstract class AbstractActionsController {

    private final AbstractActionsDuRegistreService<?> service;
    private final PiecesDesActions pieces;

    @Operation(summary = "Les actions du dossier", description = "Propositions et actions annulées comprises.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}/actions")
    public ResponseEntity<List<ActionDuRegistreDto>> lister(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.lister(id));
    }

    @Operation(summary = "Les actions qui me sont confiées (paginées)", description = "Soldées comprises, par échéance.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/actions/miennes")
    public ResponseEntity<Page<ActionDuRegistreDto>> miennes(
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(service.miennes(pageable));
    }

    @Operation(summary = "Ajouter une action", description = "Une proposition avant la validation ; engagée aussitôt pendant le traitement.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/{id}/actions")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<ActionDuRegistreDto> ajouter(@PathVariable("id") UUID id, @RequestBody ActionDuRegistreSaisie saisie) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.ajouter(id, saisie));
    }

    @Operation(summary = "Modifier une action proposée", description = "La fiche entière est attendue.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/actions/{actionId}")
    public ResponseEntity<ActionDuRegistreDto> modifier(@PathVariable("actionId") UUID actionId,
                                                        @RequestBody ActionDuRegistreSaisie saisie) {
        return ResponseEntity.ok(service.modifier(actionId, saisie));
    }

    @Operation(summary = "Supprimer une action proposée")
    @PreAuthorize("@perm.canDelete(this)")
    @DeleteMapping("/actions/{actionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> supprimer(@PathVariable("actionId") UUID actionId) {
        service.supprimer(actionId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Annuler une action engagée", description = "Le motif est obligatoire.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/actions/{actionId}/annulation")
    public ResponseEntity<ActionDuRegistreDto> annuler(@PathVariable("actionId") UUID actionId,
                                                       @RequestBody AnnulationActionSaisie saisie) {
        return ResponseEntity.ok(service.annuler(actionId, saisie.motif()));
    }

    @Operation(summary = "Confier l'action à un autre responsable", description = "Tant qu'elle reste à réaliser.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/actions/{actionId}/responsable")
    public ResponseEntity<ActionDuRegistreDto> confier(@PathVariable("actionId") UUID actionId,
                                                       @RequestBody ResponsableActionSaisie saisie) {
        return ResponseEntity.ok(service.confier(actionId, saisie.responsableId()));
    }

    @Operation(summary = "Joindre une pièce", description = "25 Mo au plus.")
    @PreAuthorize("@perm.canRead(this)")
    @PostMapping(value = "/actions/{actionId}/pieces", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<PieceDto> joindre(@PathVariable("actionId") UUID actionId, @RequestPart("fichier") MultipartFile fichier) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.joindre(actionId, fichier));
    }

    @Operation(summary = "Télécharger une pièce")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/actions/{actionId}/pieces/{pieceId}")
    public ResponseEntity<InputStreamResource> telecharger(@PathVariable("actionId") UUID actionId,
                                                           @PathVariable("pieceId") UUID pieceId) {
        PieceDAction piece = service.piece(actionId, pieceId);
        MediaType type = piece.getType() == null ? MediaType.APPLICATION_OCTET_STREAM : MediaType.parseMediaType(piece.getType());
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(piece.getNom(), StandardCharsets.UTF_8).build().toString())
                .body(new InputStreamResource(pieces.contenu(piece)));
    }

    @Operation(summary = "Retirer une pièce")
    @PreAuthorize("@perm.canRead(this)")
    @DeleteMapping("/actions/{actionId}/pieces/{pieceId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> retirer(@PathVariable("actionId") UUID actionId, @PathVariable("pieceId") UUID pieceId) {
        service.retirer(actionId, pieceId);
        return ResponseEntity.noContent().build();
    }
}
