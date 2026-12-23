package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.response.ApiResponse;
import com.qualiapproche.planification.dto.DetailIndiceDto;
import com.qualiapproche.planification.dto.EvaluationDto;
import com.qualiapproche.planification.dto.FenetreDto;
import com.qualiapproche.planification.dto.TableauDeBordDto;
import com.qualiapproche.planification.service.TableauDeBordService;
import com.qualiapproche.planification.utils.PermissionsPilotage;
import com.qualiapproche.planification.utils.UrlsPilotage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Le tableau de bord du processus (UC-02), le calcul de l'indice (UC-03), les évaluations d'un indicateur (UC-05). */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsPilotage.RACINE)
@Tag(name = "Pilotage — tableau de bord")
@RequirePermissions(read = {PermissionsPilotage.LECTURE})
public class TableauDeBordController {

    private final TableauDeBordService service;

    @Operation(summary = "Les périodes de suivi", description = "Mois, trimestres, semestres et exercice commencés ; exercice ouvert par défaut.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/processus/{processusId}/fenetres")
    public ResponseEntity<ApiResponse<List<FenetreDto>>> fenetres(@PathVariable("processusId") UUID processusId,
                                                                  @RequestParam(value = "exerciceId", required = false) UUID exerciceId) {
        return ResponseEntity.ok(ApiResponse.success(service.fenetres(processusId, exerciceId)));
    }

    @Operation(summary = "Le tableau de bord du processus",
            description = "Sans fenêtre : le dernier mois terminé de l'exercice ouvert le plus récent.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/processus/{processusId}/tableau-de-bord")
    public ResponseEntity<TableauDeBordDto> tableauDeBord(@PathVariable("processusId") UUID processusId,
                                                          @RequestParam(value = "exerciceId", required = false) UUID exerciceId,
                                                          @RequestParam(value = "fenetre", required = false) String fenetre) {
        return ResponseEntity.ok(service.tableauDeBord(processusId, exerciceId, fenetre));
    }

    @Operation(summary = "Le calcul de l'indice", description = "Poids, statut et points de chaque indicateur ; « exclu » s'il n'est pas renseigné.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/processus/{processusId}/tableau-de-bord/indice")
    public ResponseEntity<DetailIndiceDto> detailIndice(@PathVariable("processusId") UUID processusId,
                                                        @RequestParam(value = "exerciceId", required = false) UUID exerciceId,
                                                        @RequestParam(value = "fenetre", required = false) String fenetre) {
        return ResponseEntity.ok(service.detailIndice(processusId, exerciceId, fenetre));
    }

    @Operation(summary = "Les évaluations d'un indicateur", description = "Une par période validée : statut, écart, taux, tendance.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/indicateurs/{indicateurId}/evaluations")
    public ResponseEntity<ApiResponse<List<EvaluationDto>>> evaluations(@PathVariable("indicateurId") UUID indicateurId) {
        return ResponseEntity.ok(ApiResponse.success(service.evaluations(indicateurId)));
    }
}
