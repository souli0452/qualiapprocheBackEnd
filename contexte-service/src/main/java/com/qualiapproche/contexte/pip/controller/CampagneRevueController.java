package com.qualiapproche.contexte.pip.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.pip.dto.CampagneRevueDto;
import com.qualiapproche.contexte.pip.dto.CampagneRevueSaisie;
import com.qualiapproche.contexte.pip.service.CampagneRevueService;
import jakarta.validation.Valid;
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

@RestController
@RequestMapping(UrlsPIP.CAMPAGNES)
@RequirePermissions(
        create = {PermissionsPIP.PI_MONITOR},
        update = {PermissionsPIP.PI_MONITOR},
        read   = {PermissionsPIP.PI_READ})
public class CampagneRevueController {

    private final CampagneRevueService service;
    private final PermissionChecker perm;

    public CampagneRevueController(CampagneRevueService service, PermissionChecker perm) {
        this.service = service;
        this.perm = perm;
    }

    @GetMapping
    @PreAuthorize("@perm.canRead(this)")
    public List<CampagneRevueDto> lister() {
        return service.lister();
    }

    @GetMapping("/{id}")
    @PreAuthorize("@perm.canRead(this)")
    public CampagneRevueDto lire(@PathVariable UUID id) {
        return service.lire(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public CampagneRevueDto creer(@Valid @RequestBody CampagneRevueSaisie saisie) {
        return service.creer(saisie);
    }

    @PostMapping("/{id}/demarrer")
    @PreAuthorize("@perm.canUpdate(this)")
    public CampagneRevueDto demarrer(@PathVariable UUID id) {
        return service.demarrer(id);
    }

    @PostMapping("/{id}/cloturer")
    @PreAuthorize("@perm.canUpdate(this)")
    public CampagneRevueDto cloturer(@PathVariable UUID id) {
        return service.cloturer(id);
    }
}
