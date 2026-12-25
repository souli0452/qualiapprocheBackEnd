package com.qualiapproche.contexte.pip.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.pip.dto.ConclusionRevueSaisie;
import com.qualiapproche.contexte.pip.dto.RevuePIDto;
import com.qualiapproche.contexte.pip.dto.RevuePIResumeDto;
import com.qualiapproche.contexte.pip.dto.RevueSaisie;
import com.qualiapproche.contexte.pip.service.RevuePIService;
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
@RequestMapping(UrlsPIP.REVUES)
@RequirePermissions(
        create = {PermissionsPIP.PI_MONITOR},
        update = {PermissionsPIP.PI_MONITOR},
        read   = {PermissionsPIP.PI_READ})
public class RevuePIController {

    private final RevuePIService service;
    private final PermissionChecker perm;

    public RevuePIController(RevuePIService service, PermissionChecker perm) {
        this.service = service;
        this.perm = perm;
    }

    @GetMapping
    @PreAuthorize("@perm.canRead(this)")
    public Page<RevuePIResumeDto> lister(Pageable pageable) {
        return service.lister(pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@perm.canRead(this)")
    public RevuePIDto lire(@PathVariable UUID id) {
        return service.lire(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public RevuePIDto creer(@Valid @RequestBody RevueSaisie saisie) {
        return service.creer(saisie);
    }

    @PostMapping("/{id}/cloturer")
    @PreAuthorize("@perm.canUpdate(this)")
    public RevuePIDto cloturer(@PathVariable UUID id, @Valid @RequestBody ConclusionRevueSaisie saisie) {
        return service.cloturer(id, saisie);
    }
}
