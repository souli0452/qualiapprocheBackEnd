package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.contexte.dto.EvaluationEfficaciteSaisie;
import com.qualiapproche.contexte.dto.PlanSaisie;
import com.qualiapproche.contexte.dto.PlanTraitementDto;
import com.qualiapproche.contexte.dto.PreuveDto;
import com.qualiapproche.contexte.service.PlanTraitementService;
import com.qualiapproche.contexte.service.Preuves;
import com.qualiapproche.contexte.utils.PermissionsEnjeux;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/** Le plan de traitement d'un enjeu et l'évaluation de son efficacité. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/enjeux/{id}/plan")
@Tag(name = "Enjeux — plan de traitement")
@RequirePermissions(
        create = {PermissionsEnjeux.EVALUATION, PermissionsEnjeux.GESTION},
        update = {PermissionsEnjeux.EVALUATION, PermissionsEnjeux.GESTION},
        read = {PermissionsEnjeux.LECTURE}
)
public class PlanTraitementController {

    private final PlanTraitementService service;
    private final Preuves preuves;

    @Operation(summary = "Le plan, ses actions, ses évaluations et ce qu'il lui manque")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<PlanTraitementDto> lire(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.lire(id));
    }

    @Operation(summary = "Choisir la stratégie et fixer l'objectif du plan", description = "Le plan entier est attendu.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping
    public ResponseEntity<PlanTraitementDto> definir(@PathVariable("id") UUID id, @RequestBody PlanSaisie saisie) {
        return ResponseEntity.ok(service.definir(id, saisie));
    }

    @Operation(summary = "Évaluer l'efficacité du plan", description = "Une fois toutes ses actions terminées ; une preuve doit suivre.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/evaluations")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<PlanTraitementDto> evaluer(@PathVariable("id") UUID id, @RequestBody EvaluationEfficaciteSaisie saisie) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.evaluer(id, saisie));
    }

    @Operation(summary = "Joindre une preuve à une évaluation", description = "PDF, DOCX, XLSX, PPTX, PNG ou JPG, 20 Mo au plus.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping(value = "/evaluations/{evaluationId}/preuves", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<PreuveDto> joindre(@PathVariable("id") UUID id, @PathVariable("evaluationId") UUID evaluationId,
                                             @RequestPart("fichier") MultipartFile fichier) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.joindre(id, evaluationId, fichier));
    }

    @Operation(summary = "Télécharger la preuve d'une évaluation")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/evaluations/{evaluationId}/preuves/{preuveId}")
    public ResponseEntity<InputStreamResource> telecharger(@PathVariable("id") UUID id, @PathVariable("evaluationId") UUID evaluationId,
                                                           @PathVariable("preuveId") UUID preuveId) {
        return Telechargement.de(service.preuve(id, evaluationId, preuveId), preuves);
    }
}
