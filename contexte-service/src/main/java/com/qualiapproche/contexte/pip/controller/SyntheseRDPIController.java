package com.qualiapproche.contexte.pip.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.pip.dto.SyntheseRDPIDto;
import com.qualiapproche.contexte.pip.dto.SyntheseRDPISaisie;
import com.qualiapproche.contexte.pip.service.SyntheseRDPIService;
import jakarta.validation.Valid;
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

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(UrlsPIP.SYNTHESES)
@RequirePermissions(
        create = {PermissionsPIP.PI_REPORT},
        update = {PermissionsPIP.PI_VALIDATE},
        read   = {PermissionsPIP.PI_READ})
public class SyntheseRDPIController {

    private final SyntheseRDPIService service;
    private final PermissionChecker perm;

    public SyntheseRDPIController(SyntheseRDPIService service, PermissionChecker perm) {
        this.service = service;
        this.perm = perm;
    }

    @GetMapping
    @PreAuthorize("@perm.canRead(this)")
    public List<SyntheseRDPIDto> lister() {
        return service.lister();
    }

    @GetMapping("/{id}")
    @PreAuthorize("@perm.canRead(this)")
    public SyntheseRDPIDto lire(@PathVariable UUID id) {
        return service.lire(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public SyntheseRDPIDto creer(@Valid @RequestBody SyntheseRDPISaisie saisie) {
        return service.creer(saisie);
    }

    @PostMapping("/{id}/valider")
    @PreAuthorize("@perm.canUpdate(this)")
    public SyntheseRDPIDto valider(@PathVariable UUID id, @RequestParam UUID valideurId) {
        return service.valider(id, valideurId);
    }
}
