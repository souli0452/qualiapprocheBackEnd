package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.dto.ValidationHistoryDto;
import com.qualiapproche.common.dto.WorkflowInstanceDto;
import com.qualiapproche.common.dto.WorkflowStateDto;
import com.qualiapproche.contexte.service.WorkflowPIFacade;
import com.qualiapproche.contexte.utils.PermissionsPartiesInteressees;
import com.qualiapproche.contexte.utils.UrlsPIP;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Les circuits de qualification, de revue et de conflit, et les décisions qui y sont prises. */
@Tag(name = "Parties intéressées — circuit")
@RestController
@RequestMapping(UrlsPIP.CIRCUIT)
@RequiredArgsConstructor
public class WorkflowPIController {

    private final WorkflowPIFacade workflowFacade;

    @GetMapping("/{id}/circuit/etat")
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.LECTURE + "')")
    @Operation(summary = "État courant du circuit de qualification d'une PI")
    public WorkflowStateDto obtenirEtatCircuit(@PathVariable UUID id) {
        return workflowFacade.obtenirEtatCircuit(id);
    }

    @GetMapping("/{id}/circuit/historique")
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.LECTURE + "')")
    @Operation(summary = "Historique des décisions du circuit d'une PI")
    public List<ValidationHistoryDto> obtenirHistorique(@PathVariable UUID id) {
        return workflowFacade.obtenirHistorique(id);
    }

    @PostMapping("/{id}/circuit/demarrer")
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.SOUMISSION + "')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Démarre le circuit de qualification (WORKFLOW_DEFAUT_PI)")
    public WorkflowInstanceDto demarrerCircuit(@PathVariable UUID id,
                                               @RequestParam(required = false) String reference) {
        return workflowFacade.demarrerCircuitQualification(id, reference);
    }

    @PostMapping("/{id}/circuit/revue")
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.SUIVI + "')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Démarre le circuit de révision périodique (WORKFLOW_REVUE_PI)")
    public WorkflowInstanceDto demarrerCircuitRevue(@PathVariable UUID id,
                                                    @RequestParam(required = false) String reference) {
        return workflowFacade.demarrerCircuitRevue(id, reference);
    }

    @PostMapping("/{id}/circuit/conflit")
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.GESTION + "', '" + PermissionsPartiesInteressees.ARBITRAGE + "')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Démarre le circuit de conflit/arbitrage (WORKFLOW_CONFLIT_PI)")
    public WorkflowInstanceDto demarrerCircuitConflit(@PathVariable UUID id,
                                                      @RequestParam(required = false) String reference) {
        return workflowFacade.demarrerCircuitConflit(id, reference);
    }

    @PostMapping("/{id}/circuit/valider")
    // L'analyste soumet, le valideur valide : à chaque étape, le moteur n'admet que son acteur.
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.EVALUATION + "', '" + PermissionsPartiesInteressees.VALIDATION + "')")
    @Operation(summary = "Valide l'étape courante du circuit d'une PI")
    public void validerEtape(@PathVariable UUID id,
                             @RequestParam(required = false) String commentaire) {
        workflowFacade.validerEtape(id, commentaire);
    }

    @PostMapping("/{id}/circuit/rejeter")
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.VALIDATION + "')")
    @Operation(summary = "Rejette l'étape courante du circuit d'une PI")
    public void rejeterEtape(@PathVariable UUID id,
                             @RequestParam(required = false) String motif) {
        workflowFacade.rejeterEtape(id, motif);
    }

    @GetMapping("/a-decider")
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.LECTURE + "')")
    @Operation(summary = "PI en attente d'une décision de l'utilisateur courant")
    public List<UUID> piADecider() {
        return workflowFacade.piADecider();
    }
}
