package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.dto.ExigenceCreationSaisie;
import com.qualiapproche.contexte.dto.ExigenceModificationSaisie;
import com.qualiapproche.contexte.dto.ExigencePIDto;
import com.qualiapproche.contexte.dto.ExigencePIResumeDto;
import com.qualiapproche.contexte.dto.ExigenceStatutSaisie;
import com.qualiapproche.contexte.service.ExigencePIService;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Les besoins et attentes des parties intéressées, et ce qu'il en est décidé. */
@Tag(name = "Parties intéressées — exigences")
@RestController
@RequestMapping(UrlsPIP.EXIGENCES)
@RequirePermissions(
        create = {PermissionsPartiesInteressees.SOUMISSION},
        update = {PermissionsPartiesInteressees.GESTION},
        read   = {PermissionsPartiesInteressees.LECTURE})
@RequiredArgsConstructor
public class ExigencePIController {

    private final ExigencePIService service;
    private final PermissionChecker perm;

    @Operation(summary = "Les exigences que l'utilisateur peut voir")
    @GetMapping
    @PreAuthorize("@perm.canRead(this)")
    public Page<ExigencePIResumeDto> lister(Pageable pageable) {
        return service.lister(pageable);
    }

    @Operation(summary = "Lire une exigence")
    @GetMapping("/{id}")
    @PreAuthorize("@perm.canRead(this)")
    public ExigencePIDto lire(@PathVariable UUID id) {
        return service.lire(id);
    }

    @Operation(summary = "Inscrire une exigence ; elle est d'abord à analyser")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public ExigencePIDto creer(@Valid @RequestBody ExigenceCreationSaisie saisie) {
        return service.creer(saisie);
    }

    @Operation(summary = "Modifier une exigence que son statut laisse ouverte")
    @PutMapping("/{id}")
    @PreAuthorize("@perm.canUpdate(this)")
    public ExigencePIDto modifier(@PathVariable UUID id, @Valid @RequestBody ExigenceModificationSaisie saisie) {
        return service.modifier(id, saisie);
    }

    @Operation(summary = "Statuer sur une exigence ; écarter une exigence légale, réglementaire ou contractuelle revient à la direction")
    @PatchMapping("/{id}/statut")
    // Le service départage : la direction seule écarte une exigence qui l'impose.
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.VALIDATION + "', '" + PermissionsPartiesInteressees.ARBITRAGE + "')")
    public ExigencePIDto changerStatut(@PathVariable UUID id, @Valid @RequestBody ExigenceStatutSaisie saisie) {
        return service.changerStatut(id, saisie);
    }
}
