package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.dto.ActionBrouillonDto;
import com.qualiapproche.contexte.dto.ActionBrouillonSaisie;
import com.qualiapproche.contexte.service.ActionBrouillonPIService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping(UrlsPIP.ACTIONS)
@RequirePermissions(
        create = {PermissionsPartiesInteressees.SOUMISSION},
        update = {PermissionsPartiesInteressees.SOUMISSION, PermissionsPartiesInteressees.GESTION},
        read   = {PermissionsPartiesInteressees.LECTURE})
@RequiredArgsConstructor
public class ActionBrouillonPIController {

    private final ActionBrouillonPIService service;
    private final PermissionChecker perm;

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
