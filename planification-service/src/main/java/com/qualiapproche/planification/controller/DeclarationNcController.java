package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.DeclarationNcDto;
import com.qualiapproche.planification.dto.DeclarationNcSaisie;
import com.qualiapproche.planification.dto.PropositionDeNcDto;
import com.qualiapproche.planification.service.DeclarationNcService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Déclarer une NC à partir d'un écart (UC-17) : depuis la fiche indicateur ou l'alerte AL-01. Pilote
 * et copilote du processus, avec {@code pilotage-write} ici et le droit de créer une NC dans le
 * module Non-conformités.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsPilotage.RACINE)
@Tag(name = "Pilotage — actions et maîtrise")
@RequirePermissions(
        read = {PermissionsPilotage.SAISIE},
        create = {PermissionsPilotage.SAISIE}
)
public class DeclarationNcController {

    private final DeclarationNcService service;

    @Operation(summary = "Le formulaire NC pré-rempli", description = "Refusé si l'indicateur n'est pas en écart (non atteint).")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/indicateurs/{indicateurId}/declaration-nc")
    public ResponseEntity<PropositionDeNcDto> proposition(@PathVariable("indicateurId") UUID indicateurId) {
        return ResponseEntity.ok(service.proposition(indicateurId));
    }

    @Operation(summary = "Déclarer la NC", description = "Créée et soumise dans le module Non-conformités ; une seule par période en écart.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/indicateurs/{indicateurId}/declaration-nc")
    public ResponseEntity<DeclarationNcDto> declarer(@PathVariable("indicateurId") UUID indicateurId,
                                                     @RequestBody DeclarationNcSaisie saisie) {
        return ResponseEntity.ok(service.declarer(indicateurId, saisie));
    }
}
