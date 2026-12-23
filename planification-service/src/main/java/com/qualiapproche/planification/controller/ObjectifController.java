package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.response.ApiResponse;
import com.qualiapproche.planification.dto.ObjectifDetailDto;
import com.qualiapproche.planification.dto.ObjectifDto;
import com.qualiapproche.planification.dto.ObjectifSaisie;
import com.qualiapproche.planification.service.IndicateurService;
import com.qualiapproche.planification.service.ObjectifService;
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
 * Les objectifs d'un processus (UC-09, UC-04). Se lisent avec le pilotage ; se définissent avec
 * {@code pilotage-validate}, et seulement par le pilote du processus.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsPilotage.RACINE)
@Tag(name = "Pilotage — objectifs et indicateurs")
@RequirePermissions(
        create = {PermissionsPilotage.VALIDATION},
        update = {PermissionsPilotage.VALIDATION},
        read = {PermissionsPilotage.LECTURE}
)
public class ObjectifController {

    private final ObjectifService service;
    private final IndicateurService indicateurs;

    @Operation(summary = "Les objectifs du processus", description = "D'un exercice, ou de tous ; les désactivés avec inactifs=true.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/processus/{processusId}/objectifs")
    public ResponseEntity<ApiResponse<List<ObjectifDto>>> duProcessus(
            @PathVariable("processusId") UUID processusId,
            @RequestParam(value = "exerciceId", required = false) UUID exerciceId,
            @RequestParam(value = "inactifs", defaultValue = "false") boolean inactifs) {
        return ResponseEntity.ok(ApiResponse.success(service.duProcessus(processusId, exerciceId, inactifs)));
    }

    @Operation(summary = "La fiche objectif", description = "L'objectif et ses indicateurs suivis.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/objectifs/{id}")
    public ResponseEntity<ObjectifDetailDto> lire(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(new ObjectifDetailDto(service.lire(id), indicateurs.deLObjectif(id, false)));
    }

    @Operation(summary = "Créer un objectif", description = "Réservé au pilote du processus ; l'exercice doit être ouvert.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/processus/{processusId}/objectifs")
    public ResponseEntity<ObjectifDto> creer(@PathVariable("processusId") UUID processusId,
                                             @RequestBody ObjectifSaisie saisie) {
        return ResponseEntity.ok(service.creer(processusId, saisie));
    }

    @Operation(summary = "Modifier un objectif", description = "Chaque champ modifié passe au journal.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/objectifs/{id}")
    public ResponseEntity<ObjectifDto> modifier(@PathVariable("id") UUID id, @RequestBody ObjectifSaisie saisie) {
        return ResponseEntity.ok(service.modifier(id, saisie));
    }
}
