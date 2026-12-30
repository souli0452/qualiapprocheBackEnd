package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.contexte.dto.ContenuSynthese;
import com.qualiapproche.contexte.dto.SyntheseDto;
import com.qualiapproche.contexte.dto.SyntheseResumeDto;
import com.qualiapproche.contexte.dto.SyntheseSaisie;
import com.qualiapproche.contexte.enumeration.FormatExport;
import com.qualiapproche.contexte.service.SyntheseService;
import com.qualiapproche.contexte.utils.PermissionsEnjeux;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Les synthèses des enjeux pour la revue de direction (ISO 9001 §9.3.2 b). */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/enjeux/syntheses")
@Tag(name = "Enjeux — revue de direction")
@RequirePermissions(create = {PermissionsEnjeux.RESTITUTION}, read = {PermissionsEnjeux.LECTURE})
public class SyntheseController {

    private final SyntheseService service;

    @Operation(summary = "Les synthèses figées (paginées)",
            description = "Paginées en base : page (défaut 0), size (défaut 10), sort (défaut createdAt,desc).")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<Page<SyntheseResumeDto>> liste(
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(service.liste(pageable));
    }

    @Operation(summary = "Lire une synthèse figée", description = "Telle qu'au jour où elle a été figée.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{syntheseId}")
    public ResponseEntity<SyntheseDto> lire(@PathVariable("syntheseId") UUID syntheseId) {
        return ResponseEntity.ok(service.lire(syntheseId));
    }

    @Operation(summary = "Voir ce que dirait la synthèse, sans la figer")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/apercu")
    public ResponseEntity<ContenuSynthese> apercu(@RequestBody SyntheseSaisie saisie) {
        return ResponseEntity.ok(service.apercu(saisie));
    }

    @Operation(summary = "Figer la synthèse", description = "Elle ne change plus, et la direction en est prévenue.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<SyntheseDto> figer(@RequestBody SyntheseSaisie saisie) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.figer(saisie));
    }

    @Operation(summary = "Télécharger une synthèse", description = "PDF ou WORD.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{syntheseId}/fichier")
    public ResponseEntity<byte[]> fichier(@PathVariable("syntheseId") UUID syntheseId, @RequestParam("format") FormatExport format) {
        return Telechargement.de(service.fichier(syntheseId, format));
    }
}
