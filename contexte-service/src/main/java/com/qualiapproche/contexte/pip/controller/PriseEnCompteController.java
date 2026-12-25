package com.qualiapproche.contexte.pip.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.pip.dto.PriseEnCompteDto;
import com.qualiapproche.contexte.pip.dto.PriseEnCompteSaisie;
import com.qualiapproche.contexte.pip.enumeration.NiveauSatisfaction;
import com.qualiapproche.contexte.pip.service.PriseEnCompteService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping(UrlsPIP.PRISES_EN_COMPTE)
@RequirePermissions(
        create = {PermissionsPIP.PI_SUBMIT},
        update = {PermissionsPIP.PI_SUBMIT, PermissionsPIP.PI_VALIDATE},
        read   = {PermissionsPIP.PI_READ})
public class PriseEnCompteController {

    private final PriseEnCompteService service;
    private final PermissionChecker perm;

    public PriseEnCompteController(PriseEnCompteService service, PermissionChecker perm) {
        this.service = service;
        this.perm = perm;
    }

    @GetMapping("/par-pi")
    @PreAuthorize("@perm.canRead(this)")
    public Page<PriseEnCompteDto> listerParPI(@RequestParam UUID partieInteresseeId, Pageable pageable) {
        return service.listerParPI(partieInteresseeId, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@perm.canRead(this)")
    public PriseEnCompteDto lire(@PathVariable UUID id) {
        return service.lire(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public PriseEnCompteDto creer(@Valid @RequestBody PriseEnCompteSaisie saisie) {
        return service.creer(saisie);
    }

    @PostMapping("/{id}/realiser")
    @PreAuthorize("@perm.canUpdate(this)")
    public PriseEnCompteDto realiser(@PathVariable UUID id,
                                     @RequestParam(required = false) LocalDate dateRealisation,
                                     @RequestParam(required = false) NiveauSatisfaction satisfaction) {
        return service.realiser(id, dateRealisation, satisfaction);
    }
}
