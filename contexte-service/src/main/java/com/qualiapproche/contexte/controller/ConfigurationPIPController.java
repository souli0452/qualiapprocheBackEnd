package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.dto.ConfigurationPIPDto;
import com.qualiapproche.contexte.dto.ConfigurationPIPSaisie;
import com.qualiapproche.contexte.dto.CriterePertinenceDto;
import com.qualiapproche.contexte.dto.CriterePertinenceSaisie;
import com.qualiapproche.contexte.service.ConfigurationPIPService;
import com.qualiapproche.contexte.utils.PermissionsPartiesInteressees;
import com.qualiapproche.contexte.utils.UrlsPIP;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Les seuils, les fréquences de revue et les critères de pertinence d'une direction. */
@Tag(name = "Parties intéressées — paramétrage")
@RestController
@RequestMapping(UrlsPIP.CONFIG)
@RequirePermissions(
        create = {PermissionsPartiesInteressees.PARAMETRAGE},
        update = {PermissionsPartiesInteressees.PARAMETRAGE},
        read   = {PermissionsPartiesInteressees.LECTURE})
@RequiredArgsConstructor
public class ConfigurationPIPController {

    private final ConfigurationPIPService service;
    private final PermissionChecker perm;

    @Operation(summary = "Les réglages de la direction")
    @GetMapping
    @PreAuthorize("@perm.canRead(this)")
    public ConfigurationPIPDto lire() {
        return service.lire();
    }

    @Operation(summary = "Enregistrer les réglages ; le nom du responsable vient de l'annuaire")
    @PutMapping
    @PreAuthorize("@perm.canUpdate(this)")
    public ConfigurationPIPDto enregistrer(@Valid @RequestBody ConfigurationPIPSaisie saisie) {
        return service.enregistrer(saisie);
    }

    @Operation(summary = "Poser les réglages et les critères par défaut qui manquent")
    @PostMapping("/initialiser")
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.PARAMETRAGE + "')")
    public void initialiser() {
        service.initialiser();
    }

    @Operation(summary = "Les critères de pertinence de la direction")
    @GetMapping("/criteres")
    @PreAuthorize("@perm.canRead(this)")
    public List<CriterePertinenceDto> listerCriteres() {
        return service.listerCriteres();
    }

    @Operation(summary = "Créer un critère de pertinence, ou modifier celui qui porte ce code")
    @PostMapping("/criteres")
    @PreAuthorize("@perm.canCreate(this)")
    public CriterePertinenceDto enregistrerCritere(@Valid @RequestBody CriterePertinenceSaisie saisie) {
        return service.enregistrerCritere(saisie);
    }
}
