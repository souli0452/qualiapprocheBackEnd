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

    @GetMapping
    @PreAuthorize("@perm.canRead(this)")
    public Page<PartieInteresseeResumeDto> lister(@RequestParam(defaultValue = "false") boolean archives, Pageable pageable) {
        return service.lister(archives, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@perm.canRead(this)")
    public PartieInteresseeDto lire(@PathVariable UUID id) {
        return service.lire(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@perm.canCreate(this)")
    public PartieInteresseeDto creer(@Valid @RequestBody PICreationSaisie saisie) {
        return service.creer(saisie);
    }

    @PutMapping("/{id}")
    @PreAuthorize("@perm.canUpdate(this)")
    public PartieInteresseeDto modifier(@PathVariable UUID id, @Valid @RequestBody PIModificationSaisie saisie) {
        return service.modifier(id, saisie);
    }

    @PostMapping("/{id}/soumettre")
    @PreAuthorize("@perm.canCreate(this)")
    public PartieInteresseeDto soumettre(@PathVariable UUID id) {
        return service.soumettre(id);
    }

    @PostMapping("/{id}/evaluer")
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.EVALUATION + "', '" + PermissionsPartiesInteressees.GESTION + "')")
    public EvaluationPertinenceDto evaluer(@PathVariable UUID id, @Valid @RequestBody EvalPertinenceSaisie saisie) {
        return service.evaluerPertinence(id, saisie);
    }

    @PostMapping("/{id}/archiver")
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.GESTION + "')")
    public PartieInteresseeDto archiver(@PathVariable UUID id, @RequestBody ArchivageSaisie saisie) {
        return service.archiver(id, saisie.motif());
    }
}
