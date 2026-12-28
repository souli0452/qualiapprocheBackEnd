package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.contexte.dto.ArchivageSaisie;
import com.qualiapproche.contexte.dto.EvalPertinenceSaisie;
import com.qualiapproche.contexte.dto.EvaluationPertinenceDto;
import com.qualiapproche.contexte.dto.PICreationSaisie;
import com.qualiapproche.contexte.dto.PIModificationSaisie;
import com.qualiapproche.contexte.dto.PartieInteresseeDto;
import com.qualiapproche.contexte.dto.PartieInteresseeResumeDto;
import com.qualiapproche.contexte.service.PartieInteresseeService;
import com.qualiapproche.contexte.utils.PermissionsPartiesInteressees;
import com.qualiapproche.contexte.utils.UrlsPIP;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Le registre des parties intéressées. */
@Tag(name = "Parties intéressées — registre")
@RestController
@RequestMapping(UrlsPIP.PARTIES)
@RequirePermissions(
        create = {PermissionsPartiesInteressees.SOUMISSION},
        update = {PermissionsPartiesInteressees.SOUMISSION, PermissionsPartiesInteressees.EVALUATION,
                PermissionsPartiesInteressees.GESTION},
        read   = {PermissionsPartiesInteressees.LECTURE})
@RequiredArgsConstructor
public class PartieInteresseeController {

    private final PartieInteresseeService service;

    @Operation(summary = "Les parties intéressées que l'utilisateur peut voir, actives ou archivées")
    @GetMapping
    @PreAuthorize("@perm.canRead(this)")
    public Page<PartieInteresseeResumeDto> lister(@RequestParam(defaultValue = "false") boolean archives, Pageable pageable) {
        return service.lister(archives, pageable);
    }

    @Operation(summary = "Lire la fiche d'une partie intéressée")
    @GetMapping("/{id}")
    @PreAuthorize("@perm.canRead(this)")
    public PartieInteresseeDto lire(@PathVariable UUID id) {
        return service.lire(id);
    }

    @Operation(summary = "Inscrire une partie intéressée, en brouillon")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public PartieInteresseeDto creer(@Valid @RequestBody PICreationSaisie saisie) {
        return service.creer(saisie);
    }

    @Operation(summary = "Modifier la fiche d'une partie intéressée")
    @PutMapping("/{id}")
    @PreAuthorize("@perm.canUpdate(this)")
    public PartieInteresseeDto modifier(@PathVariable UUID id, @Valid @RequestBody PIModificationSaisie saisie) {
        return service.modifier(id, saisie);
    }

    @Operation(summary = "Soumettre un brouillon à l'analyse : ouvre le circuit de qualification")
    @PostMapping("/{id}/soumettre")
    @PreAuthorize("@perm.canCreate(this)")
    public PartieInteresseeDto soumettre(@PathVariable UUID id) {
        return service.soumettre(id);
    }

    @Operation(summary = "Noter tous les critères actifs ; le score et la pertinence en découlent")
    @PostMapping("/{id}/evaluer")
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.EVALUATION + "', '" + PermissionsPartiesInteressees.GESTION + "')")
    public EvaluationPertinenceDto evaluer(@PathVariable UUID id, @Valid @RequestBody EvalPertinenceSaisie saisie) {
        return service.evaluerPertinence(id, saisie);
    }

    @Operation(summary = "Archiver une fiche hors circuit, motif à l'appui")
    @PostMapping("/{id}/archiver")
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.GESTION + "')")
    public PartieInteresseeDto archiver(@PathVariable UUID id, @RequestBody ArchivageSaisie saisie) {
        return service.archiver(id, saisie.motif());
    }
}
