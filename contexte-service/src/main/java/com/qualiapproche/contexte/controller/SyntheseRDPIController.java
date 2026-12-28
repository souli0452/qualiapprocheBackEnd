package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.dto.SyntheseRDPIDto;
import com.qualiapproche.contexte.dto.SyntheseRDPISaisie;
import com.qualiapproche.contexte.service.SyntheseRDPIService;
import com.qualiapproche.contexte.utils.PermissionsPartiesInteressees;
import com.qualiapproche.contexte.utils.UrlsPIP;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** La synthèse des parties intéressées pour la revue de direction. */
@Tag(name = "Parties intéressées — synthèses")
@RestController
@RequestMapping(UrlsPIP.SYNTHESES)
@RequirePermissions(
        create = {PermissionsPartiesInteressees.RESTITUTION},
        update = {PermissionsPartiesInteressees.VALIDATION},
        read   = {PermissionsPartiesInteressees.LECTURE})
@RequiredArgsConstructor
public class SyntheseRDPIController {

    private final SyntheseRDPIService service;
    private final PermissionChecker perm;

    @Operation(summary = "Les synthèses, la plus récente d'abord")
    @GetMapping
    @PreAuthorize("@perm.canRead(this)")
    public List<SyntheseRDPIDto> lister() {
        return service.lister();
    }

    @Operation(summary = "Lire une synthèse")
    @GetMapping("/{id}")
    @PreAuthorize("@perm.canRead(this)")
    public SyntheseRDPIDto lire(@PathVariable UUID id) {
        return service.lire(id);
    }

    @Operation(summary = "Figer la synthèse d'un cycle ; ses totaux sont relevés dans le registre")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public SyntheseRDPIDto creer(@Valid @RequestBody SyntheseRDPISaisie saisie) {
        return service.creer(saisie);
    }

    @Operation(summary = "Valider une synthèse, au nom de la personne connectée")
    @PostMapping("/{id}/valider")
    @PreAuthorize("@perm.canUpdate(this)")
    public SyntheseRDPIDto valider(@PathVariable UUID id) {
        return service.valider(id);
    }
}
