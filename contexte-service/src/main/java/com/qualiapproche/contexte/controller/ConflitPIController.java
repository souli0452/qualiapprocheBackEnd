package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.dto.ArbitrageSaisie;
import com.qualiapproche.contexte.dto.ConflitPIDto;
import com.qualiapproche.contexte.dto.ConflitSaisie;
import com.qualiapproche.contexte.service.ConflitPIService;
import com.qualiapproche.contexte.utils.PermissionsPartiesInteressees;
import com.qualiapproche.contexte.utils.UrlsPIP;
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

@RestController
@RequestMapping(UrlsPIP.CONFLITS)
@RequirePermissions(
        create = {PermissionsPartiesInteressees.GESTION},
        update = {PermissionsPartiesInteressees.ARBITRAGE},
        read   = {PermissionsPartiesInteressees.LECTURE})
@RequiredArgsConstructor
public class ConflitPIController {

    private final ConflitPIService service;
    private final PermissionChecker perm;

    @GetMapping
    @PreAuthorize("@perm.canRead(this)")
    public Page<ConflitPIDto> lister(Pageable pageable) {
        return service.lister(pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public ConflitPIDto signaler(@Valid @RequestBody ConflitSaisie saisie) {
        return service.signaler(saisie);
    }

    @PostMapping("/{id}/arbitrer")
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.ARBITRAGE + "')")
    public ConflitPIDto arbitrer(@PathVariable UUID id, @Valid @RequestBody ArbitrageSaisie saisie) {
        return service.arbitrer(id, saisie);
    }

    @PostMapping("/{id}/cloturer")
    // La clôture relève de la gestion : le service exige d'abord l'arbitrage quand il est requis.
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.GESTION + "', '" + PermissionsPartiesInteressees.ARBITRAGE + "')")
    public ConflitPIDto cloturer(@PathVariable UUID id) {
        return service.cloturer(id);
    }
}
