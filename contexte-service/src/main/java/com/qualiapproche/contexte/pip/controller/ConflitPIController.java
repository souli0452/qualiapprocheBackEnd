package com.qualiapproche.contexte.pip.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.pip.dto.ArbitrageSaisie;
import com.qualiapproche.contexte.pip.dto.ConflitSaisie;
import com.qualiapproche.contexte.pip.entities.ConflitPI;
import com.qualiapproche.contexte.pip.service.ConflitPIService;
import jakarta.validation.Valid;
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
        create = {PermissionsPIP.PI_MANAGE},
        update = {PermissionsPIP.PI_ARBITRATE},
        read   = {PermissionsPIP.PI_READ})
public class ConflitPIController {

    private final ConflitPIService service;
    private final PermissionChecker perm;

    public ConflitPIController(ConflitPIService service, PermissionChecker perm) {
        this.service = service;
        this.perm = perm;
    }

    @GetMapping
    @PreAuthorize("@perm.canRead(this)")
    public Page<ConflitPI> lister(Pageable pageable) {
        return service.lister(pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public ConflitPI signaler(@Valid @RequestBody ConflitSaisie saisie) {
        return service.signaler(saisie);
    }

    @PostMapping("/{id}/arbitrer")
    @PreAuthorize("@perm.detient('" + PermissionsPIP.PI_ARBITRATE + "')")
    public ConflitPI arbitrer(@PathVariable UUID id, @Valid @RequestBody ArbitrageSaisie saisie) {
        return service.arbitrer(id, saisie);
    }

    @PostMapping("/{id}/cloturer")
    @PreAuthorize("@perm.canUpdate(this)")
    public ConflitPI cloturer(@PathVariable UUID id) {
        return service.cloturer(id);
    }
}
