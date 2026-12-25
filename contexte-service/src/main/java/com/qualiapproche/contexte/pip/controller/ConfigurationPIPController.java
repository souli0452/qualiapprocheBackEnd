package com.qualiapproche.contexte.pip.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.pip.dto.ConfigurationPIPDto;
import com.qualiapproche.contexte.pip.dto.ConfigurationPIPSaisie;
import com.qualiapproche.contexte.pip.dto.CriterePertinenceDto;
import com.qualiapproche.contexte.pip.dto.CriterePertinenceSaisie;
import com.qualiapproche.contexte.pip.service.ConfigurationPIPService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(UrlsPIP.CONFIG)
@RequirePermissions(
        create = {PermissionsPIP.PI_CONFIG},
        update = {PermissionsPIP.PI_CONFIG},
        read   = {PermissionsPIP.PI_READ})
public class ConfigurationPIPController {

    private final ConfigurationPIPService service;
    private final PermissionChecker perm;

    public ConfigurationPIPController(ConfigurationPIPService service, PermissionChecker perm) {
        this.service = service;
        this.perm = perm;
    }

    @GetMapping
    @PreAuthorize("@perm.canRead(this)")
    public ConfigurationPIPDto lire() {
        return service.lire();
    }

    @PutMapping
    @PreAuthorize("@perm.canUpdate(this)")
    public ConfigurationPIPDto enregistrer(@Valid @RequestBody ConfigurationPIPSaisie saisie) {
        return service.enregistrer(saisie);
    }

    @PostMapping("/initialiser")
    @PreAuthorize("@perm.detient('" + PermissionsPIP.PI_CONFIG + "')")
    public void initialiser() {
        service.initialiser();
    }

    @GetMapping("/criteres")
    @PreAuthorize("@perm.canRead(this)")
    public List<CriterePertinenceDto> listerCriteres() {
        return service.listerCriteres();
    }

    @PostMapping("/criteres")
    @PreAuthorize("@perm.canCreate(this)")
    public CriterePertinenceDto enregistrerCritere(@Valid @RequestBody CriterePertinenceSaisie saisie) {
        return service.enregistrerCritere(saisie);
    }
}
