package com.qualiapproche.contexte.pip.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.pip.dto.EvalPertinenceSaisie;
import com.qualiapproche.contexte.pip.dto.EvaluationPertinenceDto;
import com.qualiapproche.contexte.pip.dto.PICreationSaisie;
import com.qualiapproche.contexte.pip.dto.PIModificationSaisie;
import com.qualiapproche.contexte.pip.dto.PartieInteresseeDto;
import com.qualiapproche.contexte.pip.dto.PartieInteresseeResumeDto;
import com.qualiapproche.contexte.pip.service.PartieInteresseeService;
import jakarta.validation.Valid;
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
        create = {PermissionsPIP.PI_SUBMIT},
        update = {PermissionsPIP.PI_MANAGE},
        read   = {PermissionsPIP.PI_READ})
public class PartieInteresseeController {

    private final PartieInteresseeService service;
    private final PermissionChecker perm;

    public PartieInteresseeController(PartieInteresseeService service, PermissionChecker perm) {
        this.service = service;
        this.perm = perm;
    }

    @GetMapping
    @PreAuthorize("@perm.canRead(this)")
    public Page<PartieInteresseeResumeDto> lister(Pageable pageable) {
        return service.lister(pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@perm.canRead(this)")
    public PartieInteresseeDto lire(@PathVariable UUID id) {
        boolean avecConfidentiel = perm.detient(PermissionsPIP.PI_CONFIDENTIAL);
        return service.lire(id, avecConfidentiel);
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
    @PreAuthorize("@perm.detient('" + PermissionsPIP.PI_ASSESS + "')")
    public EvaluationPertinenceDto evaluer(@PathVariable UUID id, @Valid @RequestBody EvalPertinenceSaisie saisie) {
        return service.evaluerPertinence(id, saisie);
    }

    @PostMapping("/{id}/valider")
    @PreAuthorize("@perm.detient('" + PermissionsPIP.PI_VALIDATE + "')")
    public PartieInteresseeDto valider(@PathVariable UUID id) {
        return service.valider(id);
    }

    @PostMapping("/{id}/rejeter")
    @PreAuthorize("@perm.detient('" + PermissionsPIP.PI_VALIDATE + "')")
    public PartieInteresseeDto rejeter(@PathVariable UUID id,
                                       @RequestParam(required = false) String motif) {
        return service.rejeter(id, motif);
    }

    @PostMapping("/{id}/archiver")
    @PreAuthorize("@perm.detient('" + PermissionsPIP.PI_MANAGE + "')")
    public PartieInteresseeDto archiver(@PathVariable UUID id) {
        return service.archiver(id);
    }
}
