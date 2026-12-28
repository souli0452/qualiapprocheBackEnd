package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.dto.ConclusionRevueSaisie;
import com.qualiapproche.contexte.dto.RevuePIDto;
import com.qualiapproche.contexte.dto.RevuePIResumeDto;
import com.qualiapproche.contexte.dto.RevuePISaisie;
import com.qualiapproche.contexte.service.RevuePIService;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Le réexamen des parties intéressées. */
@Tag(name = "Parties intéressées — revues")
@RestController
@RequestMapping(UrlsPIP.REVUES)
@RequirePermissions(
        create = {PermissionsPartiesInteressees.SUIVI},
        update = {PermissionsPartiesInteressees.SUIVI},
        read   = {PermissionsPartiesInteressees.LECTURE})
@RequiredArgsConstructor
public class RevuePIController {

    private final RevuePIService service;
    private final PermissionChecker perm;

    @Operation(summary = "Les revues de la direction")
    @GetMapping
    @PreAuthorize("@perm.canRead(this)")
    public Page<RevuePIResumeDto> lister(Pageable pageable) {
        return service.lister(pageable);
    }

    @Operation(summary = "Lire une revue")
    @GetMapping("/{id}")
    @PreAuthorize("@perm.canRead(this)")
    public RevuePIDto lire(@PathVariable UUID id) {
        return service.lire(id);
    }

    @Operation(summary = "Ouvrir la revue d'une partie intéressée")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public RevuePIDto creer(@Valid @RequestBody RevuePISaisie saisie) {
        return service.creer(saisie);
    }

    @Operation(summary = "Clôturer une revue : ses conclusions sont reportées sur la fiche")
    @PostMapping("/{id}/cloturer")
    @PreAuthorize("@perm.canUpdate(this)")
    public RevuePIDto cloturer(@PathVariable UUID id, @Valid @RequestBody ConclusionRevueSaisie saisie) {
        return service.cloturer(id, saisie);
    }
}
