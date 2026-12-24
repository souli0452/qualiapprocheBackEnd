package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.contexte.dto.LienRisqueSaisie;
import com.qualiapproche.contexte.dto.LiensRisquesDto;
import com.qualiapproche.contexte.dto.PropositionRisqueDto;
import com.qualiapproche.contexte.enumeration.TypeElementLie;
import com.qualiapproche.contexte.service.LiensAvecLesRisques;
import com.qualiapproche.contexte.utils.PermissionsEnjeux;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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

/** Les risques et opportunités d'un enjeu. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/enjeux/{id}")
@Tag(name = "Enjeux — risques et opportunités")
@RequirePermissions(create = {PermissionsEnjeux.SOUMISSION, PermissionsEnjeux.GESTION}, read = {PermissionsEnjeux.LECTURE})
public class LiensRisquesController {

    private final LiensAvecLesRisques service;

    @Operation(summary = "Les risques et opportunités liés", description = "disponible=false si le module Risques ne répond pas.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/liens-risques")
    public ResponseEntity<LiensRisquesDto> liste(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.liste(id));
    }

    @Operation(summary = "Lier un risque ou une opportunité existant")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/liens-risques")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<LiensRisquesDto> lier(@PathVariable("id") UUID id, @RequestBody LienRisqueSaisie saisie) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.lier(id, saisie));
    }

    @Operation(summary = "Pré-remplir un nouveau risque ou une nouvelle opportunité", description = "Rien n'est créé.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/proposition-risque")
    public ResponseEntity<PropositionRisqueDto> proposer(@PathVariable("id") UUID id,
                                                         @RequestParam(value = "type", required = false) TypeElementLie type) {
        return ResponseEntity.ok(service.proposer(id, type));
    }
}
