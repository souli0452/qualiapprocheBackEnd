package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.dto.LienEnjeuDto;
import com.qualiapproche.contexte.dto.LienEnjeuSaisie;
import com.qualiapproche.contexte.dto.LienRODto;
import com.qualiapproche.contexte.dto.LienROSaisie;
import com.qualiapproche.contexte.service.LienPIService;
import com.qualiapproche.contexte.utils.PermissionsPartiesInteressees;
import com.qualiapproche.contexte.utils.UrlsPIP;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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

/** Ce qui relie une partie intéressée aux enjeux, aux risques et aux opportunités. */
@Tag(name = "Parties intéressées — liens")
@RestController
@RequestMapping(UrlsPIP.BASE + "/liens")
@RequirePermissions(
        create = {PermissionsPartiesInteressees.SOUMISSION},
        update = {PermissionsPartiesInteressees.SOUMISSION},
        read   = {PermissionsPartiesInteressees.LECTURE})
@RequiredArgsConstructor
public class LienPIController {

    private final LienPIService service;
    private final PermissionChecker perm;

    @Operation(summary = "Les enjeux liés à une partie intéressée")
    @GetMapping("/enjeux")
    @PreAuthorize("@perm.canRead(this)")
    public List<LienEnjeuDto> liensEnjeux(@RequestParam UUID partieInteresseeId) {
        return service.liensEnjeux(partieInteresseeId);
    }

    @Operation(summary = "Lier un enjeu ; son libellé et sa catégorie sont repris du registre")
    @PostMapping("/enjeux")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public LienEnjeuDto lierEnjeu(@Valid @RequestBody LienEnjeuSaisie saisie) {
        return service.lierEnjeu(saisie);
    }

    @Operation(summary = "Retirer le lien vers un enjeu")
    @DeleteMapping("/enjeux/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@perm.canUpdate(this)")
    public void supprimerLienEnjeu(@PathVariable UUID id) {
        service.supprimerLienEnjeu(id);
    }

    @Operation(summary = "Les risques et opportunités liés à une partie intéressée")
    @GetMapping("/risques")
    @PreAuthorize("@perm.canRead(this)")
    public List<LienRODto> liensRO(@RequestParam UUID partieInteresseeId) {
        return service.liensRO(partieInteresseeId);
    }

    @Operation(summary = "Lier un risque ou une opportunité ; typeRO vaut RISQUE ou OPPORTUNITE")
    @PostMapping("/risques")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public LienRODto lierRO(@Valid @RequestBody LienROSaisie saisie) {
        return service.lierRO(saisie);
    }

    @Operation(summary = "Retirer le lien vers un risque ou une opportunité")
    @DeleteMapping("/risques/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@perm.canUpdate(this)")
    public void supprimerLienRO(@PathVariable UUID id) {
        service.supprimerLienRO(id);
    }
}
