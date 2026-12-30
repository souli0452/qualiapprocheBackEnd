package com.qualiapproche.evaluation.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.evaluation.dto.EtapeDuCircuitDto;
import com.qualiapproche.evaluation.dto.RapportGlobalDto;
import com.qualiapproche.evaluation.service.DocumentsAuditService;
import com.qualiapproche.evaluation.service.RapportGlobalService;
import com.qualiapproche.storage.RenduDocument;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Le rapport d'un ou de plusieurs audits, et son circuit de validation.
 *
 * <p>Vérifier, approuver et renvoyer se décident au moteur de circuit, sous l'identifiant du rapport.</p>
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(AuditUrls.RAPPORTS)
@RequirePermissions(create = {"audit-conduct", "audit-write"}, update = {"audit-conduct", "audit-write"},
        delete = {"audit-conduct", "audit-write"}, read = {"audit-read", "audit-write", "audit-conduct", "audit-validate"})
public class RapportGlobalController {

    private final RapportGlobalService service;

    /** Le registre des rapports, paginé en base : page (défaut 0), size (défaut 10), sort (défaut createdAt,desc). */
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/all")
    public ResponseEntity<Page<RapportGlobalDto>> lister(
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(service.lister(pageable));
    }

    /** Qui vérifie et qui approuve un rapport, dans l'ordre : consultable avant tout audit. */
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/circuit")
    public ResponseEntity<List<EtapeDuCircuitDto>> circuit() {
        return ResponseEntity.ok(service.circuit());
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/get/{id}")
    public ResponseEntity<RapportGlobalDto> lire(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.lire(id));
    }

    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}/export")
    public ResponseEntity<byte[]> exporter(@PathVariable("id") UUID id,
                                           @RequestParam(value = "format", defaultValue = "PDF") RenduDocument.Format format) {
        DocumentsAuditService.Fichier fichier = service.exporter(id, format);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, EnTeteFichier.attachement(fichier.nom()))
                .contentType(MediaType.parseMediaType(fichier.typeMime()))
                .body(fichier.contenu());
    }

    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/create")
    public ResponseEntity<RapportGlobalDto> creer(@Valid @RequestBody RapportGlobalDto saisie) {
        return ResponseEntity.ok(service.creer(saisie));
    }

    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/update/{id}")
    public ResponseEntity<RapportGlobalDto> modifier(@PathVariable("id") UUID id, @Valid @RequestBody RapportGlobalDto saisie) {
        return ResponseEntity.ok(service.modifier(id, saisie));
    }

    @PreAuthorize("@perm.canDelete(this)")
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> supprimer(@PathVariable("id") UUID id) {
        service.supprimer(id);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/{id}/soumettre")
    public ResponseEntity<RapportGlobalDto> soumettre(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.soumettre(id));
    }
}
