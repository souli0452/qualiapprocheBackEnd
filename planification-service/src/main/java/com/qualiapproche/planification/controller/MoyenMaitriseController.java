package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.MoyenMaitriseDto;
import com.qualiapproche.planification.dto.MoyenMaitriseSaisie;
import com.qualiapproche.planification.service.MoyenMaitriseService;
import com.qualiapproche.planification.utils.PermissionsRisques;
import com.qualiapproche.planification.utils.UrlsRisques;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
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

/**
 * Les moyens de maîtrise existants d'un risque (US-12). Se lisent avec le registre ; se saisissent
 * avec les droits de la fiche, et le service vérifie ensuite qui peut modifier ce risque.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsRisques.RISQUES + "/{id}/moyens-maitrise")
@Tag(name = "Risques — moyens de maîtrise")
@RequirePermissions(
        create = {PermissionsRisques.SOUMISSION, PermissionsRisques.COTATION, PermissionsRisques.GESTION},
        update = {PermissionsRisques.SOUMISSION, PermissionsRisques.COTATION, PermissionsRisques.GESTION},
        delete = {PermissionsRisques.SOUMISSION, PermissionsRisques.COTATION, PermissionsRisques.GESTION},
        read = {PermissionsRisques.LECTURE, PermissionsRisques.GESTION}
)
public class MoyenMaitriseController {

    private final MoyenMaitriseService service;

    @Operation(summary = "Les moyens de maîtrise du risque", description = "Dans l'ordre de leur saisie.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<List<MoyenMaitriseDto>> lister(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.duRisque(id));
    }

    @Operation(summary = "Ajouter un moyen de maîtrise")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping
    public ResponseEntity<MoyenMaitriseDto> ajouter(@PathVariable("id") UUID id, @RequestBody MoyenMaitriseSaisie saisie) {
        return ResponseEntity.ok(service.ajouter(id, saisie));
    }

    @Operation(summary = "Modifier un moyen de maîtrise", description = "Son efficacité se réévalue à chaque revue.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/{moyenId}")
    public ResponseEntity<MoyenMaitriseDto> modifier(@PathVariable("id") UUID id, @PathVariable("moyenId") UUID moyenId,
                                                     @RequestBody MoyenMaitriseSaisie saisie) {
        return ResponseEntity.ok(service.modifier(id, moyenId, saisie));
    }

    @Operation(summary = "Retirer un moyen de maîtrise")
    @PreAuthorize("@perm.canDelete(this)")
    @DeleteMapping("/{moyenId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> retirer(@PathVariable("id") UUID id, @PathVariable("moyenId") UUID moyenId) {
        service.retirer(id, moyenId);
        return ResponseEntity.noContent().build();
    }
}
