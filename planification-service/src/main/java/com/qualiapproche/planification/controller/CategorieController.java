package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.CategorieDto;
import com.qualiapproche.planification.dto.CategorieSaisie;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.service.CategorieService;
import com.qualiapproche.planification.utils.PermissionsRisques;
import com.qualiapproche.planification.utils.UrlsRisques;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Les catégories (UC-05) : se lisent avec le registre, se paramètrent avec {@code RSK_CONFIG}. */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsRisques.RISQUES + "/categories")
@Tag(name = "Risques — catégories")
@RequirePermissions(
        create = {PermissionsRisques.PARAMETRAGE},
        update = {PermissionsRisques.PARAMETRAGE},
        delete = {PermissionsRisques.PARAMETRAGE},
        read = {PermissionsRisques.LECTURE, PermissionsRisques.PARAMETRAGE}
)
public class CategorieController {

    private final CategorieService service;

    @Operation(summary = "Les catégories", description = "Chaque catégorie suivie de ses sous-catégories ; livrées à la première lecture.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<List<CategorieDto>> lister(
            @Parameter(description = "RISQUE ou OPPORTUNITE : seulement celles qui classent ce type d'élément.")
            @RequestParam(value = "pour", required = false) TypeElementRO pour,
            @Parameter(description = "Vrai : seulement les catégories actives, pour une liste de choix.")
            @RequestParam(value = "actives", defaultValue = "false") boolean actives) {
        return ResponseEntity.ok(service.lister(pour, actives));
    }

    @Operation(summary = "Créer une catégorie ou une sous-catégorie")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping
    public ResponseEntity<CategorieDto> creer(@RequestBody CategorieSaisie saisie) {
        return ResponseEntity.ok(service.creer(saisie));
    }

    @Operation(summary = "Modifier une catégorie", description = "Renommer, déplacer, réordonner, retirer ou remettre.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/{id}")
    public ResponseEntity<CategorieDto> modifier(@PathVariable("id") UUID id, @RequestBody CategorieSaisie saisie) {
        return ResponseEntity.ok(service.modifier(id, saisie));
    }

    @Operation(summary = "Supprimer une catégorie", description = "Seulement si aucune fiche ne la porte ; sinon, la retirer.")
    @PreAuthorize("@perm.canDelete(this)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> supprimer(@PathVariable("id") UUID id) {
        service.supprimer(id);
        return ResponseEntity.noContent().build();
    }
}
