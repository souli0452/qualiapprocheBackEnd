package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.dto.ReleveEcouteDto;
import com.qualiapproche.contexte.dto.ReleveEcouteSaisie;
import com.qualiapproche.contexte.service.ReleveEcouteService;
import com.qualiapproche.contexte.utils.PermissionsPartiesInteressees;
import com.qualiapproche.contexte.utils.UrlsPIP;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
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

/** Les échanges avec les parties intéressées, et ce qui en ressort. */
@Tag(name = "Parties intéressées — relevés d'écoute")
@RestController
@RequestMapping(UrlsPIP.RELEVES)
@RequirePermissions(
        create = {PermissionsPartiesInteressees.SUIVI},
        update = {PermissionsPartiesInteressees.SUIVI},
        read   = {PermissionsPartiesInteressees.LECTURE})
@RequiredArgsConstructor
public class ReleveEcouteController {

    private final ReleveEcouteService service;
    private final PermissionChecker perm;

    @Operation(summary = "Les relevés d'écoute de la direction")
    @GetMapping
    @PreAuthorize("@perm.canRead(this)")
    public Page<ReleveEcouteDto> lister(Pageable pageable) {
        return service.lister(pageable);
    }

    @Operation(summary = "Les relevés d'écoute d'une partie intéressée")
    @GetMapping("/par-pi")
    @PreAuthorize("@perm.canRead(this)")
    public Page<ReleveEcouteDto> listerParPI(@RequestParam UUID partieInteresseeId, Pageable pageable) {
        return service.listerParPI(partieInteresseeId, pageable);
    }

    @Operation(summary = "Lire un relevé d'écoute")
    @GetMapping("/{id}")
    @PreAuthorize("@perm.canRead(this)")
    public ReleveEcouteDto lire(@PathVariable UUID id) {
        return service.lire(id);
    }

    @Operation(summary = "Consigner un échange, en brouillon")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public ReleveEcouteDto creer(@Valid @RequestBody ReleveEcouteSaisie saisie) {
        return service.creer(saisie);
    }

    @Operation(summary = "Valider un relevé en brouillon")
    @PostMapping("/{id}/valider")
    @PreAuthorize("@perm.canUpdate(this)")
    public ReleveEcouteDto valider(@PathVariable UUID id) {
        return service.valider(id);
    }

    @Operation(summary = "Archiver un relevé")
    @PostMapping("/{id}/archiver")
    @PreAuthorize("@perm.canUpdate(this)")
    public ReleveEcouteDto archiver(@PathVariable UUID id) {
        return service.archiver(id);
    }
}
