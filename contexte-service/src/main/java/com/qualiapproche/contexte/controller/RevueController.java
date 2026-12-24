package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.contexte.dto.EnjeuDto;
import com.qualiapproche.contexte.dto.FusionSaisie;
import com.qualiapproche.contexte.dto.MotifSaisie;
import com.qualiapproche.contexte.dto.OuvertureRevueSaisie;
import com.qualiapproche.contexte.dto.ReportRevueSaisie;
import com.qualiapproche.contexte.dto.RevueDto;
import com.qualiapproche.contexte.dto.RevueSaisie;
import com.qualiapproche.contexte.service.FusionService;
import com.qualiapproche.contexte.service.RevueService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Les revues d'un enjeu, son archivage défait, et sa fusion dans un autre. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/enjeux/{id}")
@Tag(name = "Enjeux — revues")
@RequirePermissions(
        create = {PermissionsEnjeux.SUIVI, PermissionsEnjeux.VALIDATION, PermissionsEnjeux.ARBITRAGE},
        update = {PermissionsEnjeux.SUIVI, PermissionsEnjeux.EVALUATION, PermissionsEnjeux.GESTION},
        read = {PermissionsEnjeux.LECTURE}
)
public class RevueController {

    private final RevueService service;
    private final FusionService fusions;

    @Operation(summary = "Les revues d'un enjeu, la dernière d'abord")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/revues")
    public ResponseEntity<List<RevueDto>> historique(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.historique(id));
    }

    @Operation(summary = "Ouvrir une revue sans attendre l'échéance", description = "Le motif est obligatoire.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/revues")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<EnjeuDto> ouvrir(@PathVariable("id") UUID id, @RequestBody OuvertureRevueSaisie saisie) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.ouvrir(id, saisie));
    }

    @Operation(summary = "Instruire la revue en cours", description = "Évolution constatée et suite proposée ; elle se soumet dans le circuit.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/revues/en-cours")
    public ResponseEntity<EnjeuDto> instruire(@PathVariable("id") UUID id, @RequestBody RevueSaisie saisie) {
        return ResponseEntity.ok(service.instruire(id, saisie));
    }

    @Operation(summary = "Reporter la prochaine revue", description = "Une fois par cycle, avec un motif.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/report-de-revue")
    public ResponseEntity<EnjeuDto> reporter(@PathVariable("id") UUID id, @RequestBody ReportRevueSaisie saisie) {
        return ResponseEntity.ok(service.reporter(id, saisie));
    }

    @Operation(summary = "Réactiver un enjeu archivé", description = "Une revue s'ouvre aussitôt.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/reactivation")
    public ResponseEntity<EnjeuDto> reactiver(@PathVariable("id") UUID id, @RequestBody MotifSaisie saisie) {
        return ResponseEntity.ok(service.reactiver(id, saisie.motif()));
    }

    @Operation(summary = "Fusionner cet enjeu dans un autre", description = "Il est archivé ; ses liens passent à l'autre, qui est rendu.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/fusion")
    public ResponseEntity<EnjeuDto> fusionner(@PathVariable("id") UUID id, @RequestBody FusionSaisie saisie) {
        return ResponseEntity.ok(fusions.fusionner(id, saisie.enjeuId()));
    }
}
