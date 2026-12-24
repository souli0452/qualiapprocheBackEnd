package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.response.ApiResponse;
import com.qualiapproche.planification.dto.ExerciceDto;
import com.qualiapproche.planification.service.ExerciceService;
import com.qualiapproche.planification.utils.PermissionsPilotage;
import com.qualiapproche.planification.utils.UrlsPilotage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Les exercices de pilotage : se lisent avec le pilotage (liste « Exercice » du formulaire
 * objectif), s'ouvrent et se clôturent avec {@code pilotage-config}.
 *
 * <p>La liste est enveloppée à la main : {@code GlobalResponseHandler} paginerait d'office une
 * réponse de type {@code List}.</p>
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsPilotage.EXERCICES)
@Tag(name = "Pilotage — paramétrage")
@RequirePermissions(
        create = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION},
        update = {PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION},
        read = {PermissionsPilotage.LECTURE, PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_LECTURE}
)
public class ExerciceController {

    private final ExerciceService service;

    @Operation(summary = "Les exercices de la direction")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<ApiResponse<List<ExerciceDto>>> lister() {
        return ResponseEntity.ok(ApiResponse.success(service.lister()));
    }

    @Operation(summary = "Lire un exercice")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}")
    public ResponseEntity<ExerciceDto> lire(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.lire(id));
    }

    @Operation(summary = "Ouvrir un exercice")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping
    public ResponseEntity<ExerciceDto> creer(@RequestBody ExerciceDto saisie) {
        return ResponseEntity.ok(service.creer(saisie));
    }

    @Operation(summary = "Modifier un exercice")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/{id}")
    public ResponseEntity<ExerciceDto> modifier(@PathVariable("id") UUID id, @RequestBody ExerciceDto saisie) {
        return ResponseEntity.ok(service.modifier(id, saisie));
    }

    @Operation(summary = "Clôturer un exercice",
            description = "Fige ses résultats. S'il en reste en brouillon ou à valider, répond 409 tant que confirme=true n'est pas passé.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/cloturer")
    public ResponseEntity<ExerciceDto> cloturer(@PathVariable("id") UUID id,
                                                @RequestParam(value = "confirme", defaultValue = "false") boolean confirme) {
        return ResponseEntity.ok(service.cloturer(id, confirme));
    }
}
