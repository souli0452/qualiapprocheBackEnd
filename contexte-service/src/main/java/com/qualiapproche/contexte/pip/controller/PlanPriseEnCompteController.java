package com.qualiapproche.contexte.pip.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.pip.dto.PlanSaisie;
import com.qualiapproche.contexte.pip.entities.PlanPriseEnCompte;
import com.qualiapproche.contexte.pip.service.PlanPriseEnCompteService;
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
@RequestMapping(UrlsPIP.PLANS)
@RequirePermissions(
        create = {PermissionsPIP.PI_MANAGE},
        update = {PermissionsPIP.PI_MANAGE},
        read   = {PermissionsPIP.PI_READ})
public class PlanPriseEnCompteController {

    private final PlanPriseEnCompteService service;
    private final PermissionChecker perm;

    public PlanPriseEnCompteController(PlanPriseEnCompteService service, PermissionChecker perm) {
        this.service = service;
        this.perm = perm;
    }

    @GetMapping
    @PreAuthorize("@perm.canRead(this)")
    public Page<PlanPriseEnCompte> lister(Pageable pageable) {
        return service.lister(pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public PlanPriseEnCompte creer(@Valid @RequestBody PlanSaisie saisie) {
        return service.creer(saisie);
    }

    @PostMapping("/{id}/realiser")
    @PreAuthorize("@perm.canUpdate(this)")
    public PlanPriseEnCompte marquerRealise(@PathVariable UUID id) {
        return service.marquerRealise(id);
    }
}
