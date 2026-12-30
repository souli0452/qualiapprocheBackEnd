package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.entities.ParametresRemontee;
import com.qualiapproche.planification.service.ParametresRemonteeService;
import com.qualiapproche.planification.utils.PermissionsRisques;
import com.qualiapproche.planification.utils.UrlsRisques;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Les paramètres de réception des remontées NC (diagramme de classes : ParametreRemontee) :
 * étape du circuit où la question est posée, réponse obligatoire, qualifieur, délai, retour
 * vers la fiche NC. Se lisent avec le module, se paramètrent avec {@code RSK_CONFIG}.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsRisques.REGLAGES + "/remontees")
@Tag(name = "Risques — paramètres des remontées NC")
@RequirePermissions(
        update = {PermissionsRisques.PARAMETRAGE},
        read = {PermissionsRisques.LECTURE, PermissionsRisques.PARAMETRAGE}
)
public class ParametresRemonteeController {

    private final ParametresRemonteeService service;

    @Operation(summary = "Les paramètres des remontées NC",
            description = "Étape de question, réponse obligatoire, qualifieur, délai de qualification, retour à la fiche NC, autres sources.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<ParametresRemontee> lire() {
        return ResponseEntity.ok(service.lire());
    }

    @Operation(summary = "Enregistrer les paramètres des remontées NC")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping
    public ResponseEntity<ParametresRemontee> enregistrer(@RequestBody ParametresRemontee saisie) {
        return ResponseEntity.ok(service.enregistrer(saisie));
    }
}
