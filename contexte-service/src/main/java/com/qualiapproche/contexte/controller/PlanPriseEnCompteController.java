package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.dto.PlanPriseEnCompteDto;
import com.qualiapproche.contexte.dto.PlanPriseEnCompteSaisie;
import com.qualiapproche.contexte.service.PlanPriseEnCompteService;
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
@RequestMapping(UrlsPIP.PLANS)
@RequirePermissions(
        create = {PermissionsPartiesInteressees.GESTION},
        update = {PermissionsPartiesInteressees.GESTION},
        read   = {PermissionsPartiesInteressees.LECTURE})
@RequiredArgsConstructor
public class PlanPriseEnCompteController {

    private final PlanPriseEnCompteService service;
    private final PermissionChecker perm;

    @GetMapping
    @PreAuthorize("@perm.canRead(this)")
    public Page<PlanPriseEnCompteDto> lister(Pageable pageable) {
        return service.lister(pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public PlanPriseEnCompteDto creer(@Valid @RequestBody PlanPriseEnCompteSaisie saisie) {
        return service.creer(saisie);
    }

    @PostMapping("/{id}/realiser")
    @PreAuthorize("@perm.canUpdate(this)")
    public PlanPriseEnCompteDto marquerRealise(@PathVariable UUID id) {
        return service.marquerRealise(id);
    }
}
