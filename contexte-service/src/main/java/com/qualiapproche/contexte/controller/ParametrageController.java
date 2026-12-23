package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.contexte.dto.CategorieDto;
import com.qualiapproche.contexte.dto.CategorieSaisie;
import com.qualiapproche.contexte.dto.MethodeDto;
import com.qualiapproche.contexte.dto.MethodeSaisie;
import com.qualiapproche.contexte.dto.ParametrageDto;
import com.qualiapproche.contexte.dto.ReglagesSaisie;
import com.qualiapproche.contexte.dto.RepereDto;
import com.qualiapproche.contexte.dto.RepereSaisie;
import com.qualiapproche.contexte.service.ParametrageService;
import com.qualiapproche.contexte.utils.PermissionsEnjeux;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Le paramétrage du module. Sa lecture nourrit aussi les formulaires : elle suit le droit de lecture. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/parametrage-enjeux")
@Tag(name = "Enjeux — paramétrage")
@RequirePermissions(
        create = {PermissionsEnjeux.PARAMETRAGE},
        update = {PermissionsEnjeux.PARAMETRAGE},
        read = {PermissionsEnjeux.LECTURE, PermissionsEnjeux.PARAMETRAGE}
)
public class ParametrageController {

    private final ParametrageService service;

    @Operation(summary = "Réglages, cotation en vigueur, catégories, orientations et résultats attendus")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<ParametrageDto> lire() {
        return ResponseEntity.ok(service.lire());
    }

    @Operation(summary = "Régler la méthode par défaut, les fréquences et les cas d'arbitrage",
            description = "Un réglage absent de la requête ne change pas.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping
    public ResponseEntity<ParametrageDto> regler(@RequestBody ReglagesSaisie saisie) {
        return ResponseEntity.ok(service.regler(saisie));
    }

    @Operation(summary = "Les versions de la cotation pondérée")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/methodes")
    public ResponseEntity<List<MethodeDto>> versions() {
        return ResponseEntity.ok(service.versions());
    }

    @Operation(summary = "Publier une nouvelle version de la cotation",
            description = "Les poids totalisent 100. Les évaluations déjà faites gardent leur version.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/methodes")
    public ResponseEntity<MethodeDto> publier(@RequestBody MethodeSaisie saisie) {
        return ResponseEntity.ok(service.publier(saisie));
    }

    @Operation(summary = "Ajouter une catégorie ou une sous-catégorie")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/categories")
    public ResponseEntity<CategorieDto> creerCategorie(@RequestBody CategorieSaisie saisie) {
        return ResponseEntity.ok(service.enregistrerCategorie(null, saisie));
    }

    @Operation(summary = "Modifier ou retirer une catégorie")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/categories/{id}")
    public ResponseEntity<CategorieDto> modifierCategorie(@PathVariable("id") UUID id, @RequestBody CategorieSaisie saisie) {
        return ResponseEntity.ok(service.enregistrerCategorie(id, saisie));
    }

    @Operation(summary = "Ajouter une orientation stratégique ou un résultat attendu")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/reperes")
    public ResponseEntity<RepereDto> creerRepere(@RequestBody RepereSaisie saisie) {
        return ResponseEntity.ok(service.enregistrerRepere(null, saisie));
    }

    @Operation(summary = "Modifier ou retirer une orientation ou un résultat attendu")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/reperes/{id}")
    public ResponseEntity<RepereDto> modifierRepere(@PathVariable("id") UUID id, @RequestBody RepereSaisie saisie) {
        return ResponseEntity.ok(service.enregistrerRepere(id, saisie));
    }
}
