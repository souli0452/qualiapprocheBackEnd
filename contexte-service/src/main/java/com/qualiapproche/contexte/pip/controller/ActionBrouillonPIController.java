package com.qualiapproche.contexte.pip.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.pip.dto.ActionBrouillonDto;
import com.qualiapproche.contexte.pip.dto.ActionBrouillonSaisie;
import com.qualiapproche.contexte.pip.service.ActionBrouillonPIService;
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
@RequestMapping(UrlsPIP.ACTIONS)
@RequirePermissions(
        create = {PermissionsPIP.PI_SUBMIT},
        update = {PermissionsPIP.PI_SUBMIT, PermissionsPIP.PI_MANAGE},
        read   = {PermissionsPIP.PI_READ})
public class ActionBrouillonPIController {

    private final ActionBrouillonPIService service;
    private final PermissionChecker perm;

    public ActionBrouillonPIController(ActionBrouillonPIService service, PermissionChecker perm) {
        this.service = service;
        this.perm = perm;
    }

    @GetMapping("/par-pi")
    @PreAuthorize("@perm.canRead(this)")
    public Page<ActionBrouillonDto> listerParPI(@RequestParam UUID partieInteresseeId, Pageable pageable) {
        return service.listerParPI(partieInteresseeId, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@perm.canRead(this)")
    public ActionBrouillonDto lire(@PathVariable UUID id) {
        return service.lire(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public ActionBrouillonDto creer(@Valid @RequestBody ActionBrouillonSaisie saisie) {
        return service.creer(saisie);
    }

    @PostMapping("/{id}/formaliser")
    @PreAuthorize("@perm.canUpdate(this)")
    public ActionBrouillonDto formaliser(@PathVariable UUID id, @RequestParam UUID actionExterneId) {
        return service.formaliser(id, actionExterneId);
    }
}
