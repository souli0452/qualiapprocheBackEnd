package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.dto.CampagneRevueDto;
import com.qualiapproche.contexte.dto.CampagneRevueSaisie;
import com.qualiapproche.contexte.service.CampagneRevueService;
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

/** Les campagnes de revue : un ensemble de fiches à réexaminer sur un cycle. */
@Tag(name = "Parties intéressées — campagnes de revue")
@RestController
@RequestMapping(UrlsPIP.CAMPAGNES)
@RequirePermissions(
        create = {PermissionsPartiesInteressees.SUIVI},
        update = {PermissionsPartiesInteressees.SUIVI},
        read   = {PermissionsPartiesInteressees.LECTURE})
@RequiredArgsConstructor
public class CampagneRevueController {

    private final CampagneRevueService service;
    private final PermissionChecker perm;

    @Operation(summary = "Les campagnes de revue, la plus récente d'abord")
    @GetMapping
    @PreAuthorize("@perm.canRead(this)")
    public List<CampagneRevueDto> lister() {
        return service.lister();
    }

    @Operation(summary = "Lire une campagne et son avancement")
    @GetMapping("/{id}")
    @PreAuthorize("@perm.canRead(this)")
    public CampagneRevueDto lire(@PathVariable UUID id) {
        return service.lire(id);
    }

    @Operation(summary = "Préparer la campagne d'un cycle ; une seule par année et par cycle")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public CampagneRevueDto creer(@Valid @RequestBody CampagneRevueSaisie saisie) {
        return service.creer(saisie);
    }

    @Operation(summary = "Démarrer une campagne en préparation")
    @PostMapping("/{id}/demarrer")
    @PreAuthorize("@perm.canUpdate(this)")
    public CampagneRevueDto demarrer(@PathVariable UUID id) {
        return service.demarrer(id);
    }

    @Operation(summary = "Clôturer une campagne, même si toutes ses fiches ne sont pas revues")
    @PostMapping("/{id}/cloturer")
    @PreAuthorize("@perm.canUpdate(this)")
    public CampagneRevueDto cloturer(@PathVariable UUID id) {
        return service.cloturer(id);
    }
}
