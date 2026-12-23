package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.common.response.ApiResponse;
import com.qualiapproche.planification.dto.DesactivationSaisie;
import com.qualiapproche.planification.dto.IndicateurDetailDto;
import com.qualiapproche.planification.dto.IndicateurDto;
import com.qualiapproche.planification.dto.IndicateurSaisie;
import com.qualiapproche.planification.service.IndicateurService;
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
 * Les indicateurs d'un processus (UC-10, UC-11, UC-05). Se lisent avec le pilotage ; se
 * définissent et se désactivent avec {@code pilotage-validate}, par le pilote du processus.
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
public class IndicateurController {

    private final IndicateurService service;

    @Operation(summary = "Les indicateurs du processus", description = "D'un exercice, ou de tous ; les désactivés avec inactifs=true.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/processus/{processusId}/indicateurs")
    public ResponseEntity<ApiResponse<List<IndicateurDto>>> duProcessus(
            @PathVariable("processusId") UUID processusId,
            @RequestParam(value = "exerciceId", required = false) UUID exerciceId,
            @RequestParam(value = "inactifs", defaultValue = "false") boolean inactifs) {
        return ResponseEntity.ok(ApiResponse.success(service.duProcessus(processusId, exerciceId, inactifs)));
    }

    @Operation(summary = "La fiche indicateur", description = "Ses paramètres et ses périodes de mesure.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/indicateurs/{id}")
    public ResponseEntity<IndicateurDetailDto> lire(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.lire(id));
    }

    @Operation(summary = "Créer un indicateur", description = "Rattaché à l'objectif du chemin ; ses périodes de mesure sont générées.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/objectifs/{objectifId}/indicateurs")
    public ResponseEntity<IndicateurDto> creer(@PathVariable("objectifId") UUID objectifId,
                                               @RequestBody IndicateurSaisie saisie) {
        return ResponseEntity.ok(service.creer(objectifId, saisie));
    }

    @Operation(summary = "Modifier un indicateur",
            description = "Chaque champ modifié passe au journal ; les périodes sont régénérées si la fréquence, "
                    + "le délai ou la mise en suivi change.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/indicateurs/{id}")
    public ResponseEntity<IndicateurDto> modifier(@PathVariable("id") UUID id, @RequestBody IndicateurSaisie saisie) {
        return ResponseEntity.ok(service.modifier(id, saisie));
    }

    @Operation(summary = "Arrêter le suivi d'un indicateur", description = "Historique conservé ; les périodes après l'arrêt sont retirées.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/indicateurs/{id}/desactiver")
    public ResponseEntity<IndicateurDto> desactiver(@PathVariable("id") UUID id, @RequestBody DesactivationSaisie saisie) {
        return ResponseEntity.ok(service.desactiver(id, saisie));
    }
}
