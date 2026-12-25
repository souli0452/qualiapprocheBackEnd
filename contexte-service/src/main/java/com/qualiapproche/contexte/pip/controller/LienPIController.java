package com.qualiapproche.contexte.pip.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.pip.dto.LienEnjeuDto;
import com.qualiapproche.contexte.pip.dto.LienEnjeuSaisie;
import com.qualiapproche.contexte.pip.dto.LienRODto;
import com.qualiapproche.contexte.pip.dto.LienROSaisie;
import com.qualiapproche.contexte.pip.service.LienPIService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping(UrlsPIP.BASE + "/liens")
@RequirePermissions(
        create = {PermissionsPIP.PI_SUBMIT},
        update = {PermissionsPIP.PI_SUBMIT},
        read   = {PermissionsPIP.PI_READ})
public class LienPIController {

    private final LienPIService service;
    private final PermissionChecker perm;

    public LienPIController(LienPIService service, PermissionChecker perm) {
        this.service = service;
        this.perm = perm;
    }

    @GetMapping("/enjeux")
    @PreAuthorize("@perm.canRead(this)")
    public List<LienEnjeuDto> liensEnjeux(@RequestParam UUID partieInteresseeId) {
        return service.liensEnjeux(partieInteresseeId);
    }

    @PostMapping("/enjeux")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public LienEnjeuDto lierEnjeu(@Valid @RequestBody LienEnjeuSaisie saisie) {
        return service.lierEnjeu(saisie);
    }

    @DeleteMapping("/enjeux/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@perm.canUpdate(this)")
    public void supprimerLienEnjeu(@PathVariable UUID id) {
        service.supprimerLienEnjeu(id);
    }

    @GetMapping("/risques")
    @PreAuthorize("@perm.canRead(this)")
    public List<LienRODto> liensRO(@RequestParam UUID partieInteresseeId) {
        return service.liensRO(partieInteresseeId);
    }

    @PostMapping("/risques")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public LienRODto lierRO(@Valid @RequestBody LienROSaisie saisie) {
        return service.lierRO(saisie);
    }

    @DeleteMapping("/risques/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@perm.canUpdate(this)")
    public void supprimerLienRO(@PathVariable UUID id) {
        service.supprimerLienRO(id);
    }
}
