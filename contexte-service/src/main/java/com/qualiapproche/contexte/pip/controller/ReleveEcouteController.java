package com.qualiapproche.contexte.pip.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.pip.dto.ReleveEcouteDto;
import com.qualiapproche.contexte.pip.dto.ReleveEcouteSaisie;
import com.qualiapproche.contexte.pip.service.ReleveEcouteService;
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

import java.util.UUID;

@RestController
@RequestMapping(UrlsPIP.RELEVES)
@RequirePermissions(
        create = {PermissionsPIP.PI_MONITOR},
        update = {PermissionsPIP.PI_MONITOR},
        read   = {PermissionsPIP.PI_READ})
public class ReleveEcouteController {

    private final ReleveEcouteService service;
    private final PermissionChecker perm;

    public ReleveEcouteController(ReleveEcouteService service, PermissionChecker perm) {
        this.service = service;
        this.perm = perm;
    }

    @GetMapping
    @PreAuthorize("@perm.canRead(this)")
    public Page<ReleveEcouteDto> lister(Pageable pageable) {
        return service.lister(pageable);
    }

    @GetMapping("/par-pi")
    @PreAuthorize("@perm.canRead(this)")
    public Page<ReleveEcouteDto> listerParPI(@RequestParam UUID partieInteresseeId, Pageable pageable) {
        return service.listerParPI(partieInteresseeId, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@perm.canRead(this)")
    public ReleveEcouteDto lire(@PathVariable UUID id) {
        return service.lire(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public ReleveEcouteDto creer(@Valid @RequestBody ReleveEcouteSaisie saisie) {
        return service.creer(saisie);
    }

    @PostMapping("/{id}/valider")
    @PreAuthorize("@perm.canUpdate(this)")
    public ReleveEcouteDto valider(@PathVariable UUID id) {
        return service.valider(id);
    }

    @PostMapping("/{id}/archiver")
    @PreAuthorize("@perm.canUpdate(this)")
    public ReleveEcouteDto archiver(@PathVariable UUID id) {
        return service.archiver(id);
    }
}
