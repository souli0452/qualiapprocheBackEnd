package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.contexte.dto.ComparaisonDto;
import com.qualiapproche.contexte.dto.VersionDto;
import com.qualiapproche.contexte.service.VersionsService;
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

/** Les versions d'une fiche et leur comparaison. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/enjeux/{id}/versions")
@Tag(name = "Enjeux — versions")
@RequirePermissions(read = {PermissionsEnjeux.LECTURE})
public class VersionsController {

    private final VersionsService service;

    @Operation(summary = "Les versions de la fiche, de la première à l'actuelle")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<List<VersionDto>> liste(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.liste(id));
    }

    @Operation(summary = "Comparer deux versions", description = "Seuls les champs qui diffèrent sont rendus.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/comparaison")
    public ResponseEntity<ComparaisonDto> comparer(@PathVariable("id") UUID id, @RequestParam("de") int de, @RequestParam("vers") int vers) {
        return ResponseEntity.ok(service.comparer(id, de, vers));
    }
}
