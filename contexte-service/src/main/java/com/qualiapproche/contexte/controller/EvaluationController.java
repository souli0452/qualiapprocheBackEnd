package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.contexte.dto.EnjeuDto;
import com.qualiapproche.contexte.dto.EvaluationDto;
import com.qualiapproche.contexte.dto.EvaluationSaisie;
import com.qualiapproche.contexte.dto.SimulationDto;
import com.qualiapproche.contexte.dto.SimulationSaisie;
import com.qualiapproche.contexte.service.EvaluationService;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** L'évaluation de la pertinence. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/enjeux")
@Tag(name = "Enjeux — évaluation")
@RequirePermissions(
        create = {PermissionsEnjeux.EVALUATION, PermissionsEnjeux.GESTION},
        read = {PermissionsEnjeux.LECTURE}
)
public class EvaluationController {

    private final EvaluationService service;

    @Operation(summary = "Les évaluations successives d'un enjeu, la dernière d'abord")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}/evaluations")
    public ResponseEntity<List<EvaluationDto>> historique(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.historique(id));
    }

    @Operation(summary = "Évaluer un enjeu", description = "S'ajoute aux évaluations précédentes, qui ne changent pas.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/{id}/evaluations")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<EnjeuDto> evaluer(@PathVariable("id") UUID id, @RequestBody EvaluationSaisie saisie) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.evaluer(id, saisie));
    }

    @Operation(summary = "Coter sans enregistrer", description = "Pour montrer le score et la priorité pendant la saisie.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/evaluations/simulation")
    public ResponseEntity<SimulationDto> simuler(@RequestBody SimulationSaisie saisie) {
        return ResponseEntity.ok(service.simuler(saisie));
    }
}
