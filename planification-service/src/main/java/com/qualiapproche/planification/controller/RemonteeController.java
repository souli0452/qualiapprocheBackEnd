package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.enumeration.StatutRemontee;
import com.qualiapproche.planification.dto.IntegrationOpportuniteSaisie;
import com.qualiapproche.planification.dto.IntegrationRisqueSaisie;
import com.qualiapproche.planification.dto.PropositionRemonteeDto;
import com.qualiapproche.planification.dto.PropositionRemonteeResumeDto;
import com.qualiapproche.planification.dto.RattachementSaisie;
import com.qualiapproche.planification.dto.RejetSaisie;
import com.qualiapproche.planification.dto.RequalificationSaisie;
import com.qualiapproche.planification.service.QualificationRemonteeService;
import com.qualiapproche.planification.utils.PermissionsRisques;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/remontees")
@Tag(name = "Remontées des non-conformités")
@RequirePermissions(
        create = PermissionsRisques.GESTION,
        update = PermissionsRisques.GESTION,
        read = {PermissionsRisques.LECTURE, PermissionsRisques.GESTION}
)
public class RemonteeController {

    private final QualificationRemonteeService service;

    @Operation(summary = "Les remontées NC à qualifier et qualifiées (paginées)",
            description = "Filtrables par statut et hors-délai ; page (défaut 0), size (défaut 10), "
                    + "sort (défaut recueLe,desc).")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<Page<PropositionRemonteeResumeDto>> lister(
            @RequestParam(value = "statut", required = false) StatutRemontee statut,
            @RequestParam(value = "horsDelai", required = false) Boolean horsDelai,
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(service.lister(statut, horsDelai, pageable));
    }

    @Operation(summary = "Le contenu complet et les assistants préremplis")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}")
    public ResponseEntity<PropositionRemonteeDto> lire(@PathVariable UUID id) {
        return ResponseEntity.ok(service.lire(id));
    }

    @Operation(summary = "Créer ou compléter le risque prérempli",
            description = "soumettre=false conserve A_QUALIFIER ; soumettre=true ouvre l'Analyse puis passe INTEGRE.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/{id}/risque")
    public ResponseEntity<PropositionRemonteeDto> integrerRisque(@PathVariable UUID id,
                                                                  @RequestBody IntegrationRisqueSaisie saisie) {
        return ResponseEntity.ok(service.integrerRisque(id, saisie));
    }

    @Operation(summary = "Créer ou compléter l'opportunité préremplie")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/{id}/opportunite")
    public ResponseEntity<PropositionRemonteeDto> integrerOpportunite(@PathVariable UUID id,
                                                                       @RequestBody IntegrationOpportuniteSaisie saisie) {
        return ResponseEntity.ok(service.integrerOpportunite(id, saisie));
    }

    @Operation(summary = "Rattacher la NC et sa cause à un risque existant")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/rattachement")
    public ResponseEntity<PropositionRemonteeDto> rattacher(@PathVariable UUID id,
                                                             @RequestBody RattachementSaisie saisie) {
        return ResponseEntity.ok(service.rattacher(id, saisie));
    }

    @Operation(summary = "Requalifier un risque en opportunité ou inversement, avec motif")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/requalification")
    public ResponseEntity<PropositionRemonteeDto> requalifier(@PathVariable UUID id,
                                                               @RequestBody RequalificationSaisie saisie) {
        return ResponseEntity.ok(service.requalifier(id, saisie));
    }

    @Operation(summary = "Rejeter la remontée, avec motif")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/rejet")
    public ResponseEntity<PropositionRemonteeDto> rejeter(@PathVariable UUID id, @RequestBody RejetSaisie saisie) {
        return ResponseEntity.ok(service.rejeter(id, saisie));
    }
}
