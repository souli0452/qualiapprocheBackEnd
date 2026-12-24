package com.qualiapproche.contexte.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.contexte.dto.AnalyseDto;
import com.qualiapproche.contexte.dto.AnalyseResumeDto;
import com.qualiapproche.contexte.dto.AnalyseSaisie;
import com.qualiapproche.contexte.dto.EnjeuDto;
import com.qualiapproche.contexte.dto.FacteurSaisie;
import com.qualiapproche.contexte.dto.PromotionSaisie;
import com.qualiapproche.contexte.dto.RattachementSaisie;
import com.qualiapproche.contexte.enumeration.MethodeAnalyse;
import com.qualiapproche.contexte.enumeration.StatutAnalyse;
import com.qualiapproche.contexte.service.AnalyseService;
import com.qualiapproche.contexte.utils.PermissionsEnjeux;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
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

import java.util.UUID;

/** Les analyses SWOT et PESTEL. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/analyses-contexte")
@Tag(name = "Enjeux — analyses SWOT et PESTEL")
@RequirePermissions(
        create = {PermissionsEnjeux.SOUMISSION, PermissionsEnjeux.GESTION},
        update = {PermissionsEnjeux.SOUMISSION, PermissionsEnjeux.GESTION},
        read = {PermissionsEnjeux.LECTURE},
        delete = {PermissionsEnjeux.SOUMISSION, PermissionsEnjeux.GESTION}
)
public class AnalyseController {

    private final AnalyseService service;

    @Operation(summary = "Les analyses SWOT et PESTEL")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<Page<AnalyseResumeDto>> lister(
            @RequestParam(value = "methode", required = false) MethodeAnalyse methode,
            @RequestParam(value = "statut", required = false) StatutAnalyse statut,
            @RequestParam(value = "texte", required = false) String texte,
            @PageableDefault(size = 20) Pageable page) {
        return ResponseEntity.ok(service.lister(methode, statut, texte, page));
    }

    @Operation(summary = "Une analyse, case par case")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}")
    public ResponseEntity<AnalyseDto> lire(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.lire(id));
    }

    @Operation(summary = "Créer une analyse", description = "La méthode ne se change plus ensuite.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<AnalyseDto> creer(@RequestBody AnalyseSaisie saisie) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.creer(saisie));
    }

    @Operation(summary = "Modifier une analyse", description = "Refusé une fois l'analyse finalisée.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/{id}")
    public ResponseEntity<AnalyseDto> modifier(@PathVariable("id") UUID id, @RequestBody AnalyseSaisie saisie) {
        return ResponseEntity.ok(service.modifier(id, saisie));
    }

    @Operation(summary = "Supprimer une analyse", description = "Refusé si un enjeu en est issu, ou si elle est finalisée.")
    @PreAuthorize("@perm.canDelete(this)")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> supprimer(@PathVariable("id") UUID id) {
        service.supprimer(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Ajouter un facteur à la grille", description = "Rend l'analyse entière.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/facteurs")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<AnalyseDto> ajouterFacteur(@PathVariable("id") UUID id, @RequestBody FacteurSaisie saisie) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.ajouterFacteur(id, saisie));
    }

    @Operation(summary = "Modifier un facteur ou le changer de case")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/{id}/facteurs/{facteurId}")
    public ResponseEntity<AnalyseDto> modifierFacteur(@PathVariable("id") UUID id, @PathVariable("facteurId") UUID facteurId,
                                                      @RequestBody FacteurSaisie saisie) {
        return ResponseEntity.ok(service.modifierFacteur(id, facteurId, saisie));
    }

    @Operation(summary = "Retirer un facteur", description = "Refusé s'il a déjà donné un enjeu.")
    @PreAuthorize("@perm.canUpdate(this)")
    @DeleteMapping("/{id}/facteurs/{facteurId}")
    public ResponseEntity<AnalyseDto> supprimerFacteur(@PathVariable("id") UUID id, @PathVariable("facteurId") UUID facteurId) {
        return ResponseEntity.ok(service.supprimerFacteur(id, facteurId));
    }

    @Operation(summary = "Promouvoir un facteur en enjeu", description = "L'enjeu naît au brouillon, pré-rempli ; le lien est définitif.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/{id}/facteurs/{facteurId}/promotion")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<EnjeuDto> promouvoir(@PathVariable("id") UUID id, @PathVariable("facteurId") UUID facteurId,
                                               @RequestBody(required = false) PromotionSaisie saisie) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.promouvoir(id, facteurId, saisie));
    }

    @Operation(summary = "Rattacher un facteur à un enjeu existant", description = "Le lien est définitif.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/facteurs/{facteurId}/rattachement")
    public ResponseEntity<AnalyseDto> rattacher(@PathVariable("id") UUID id, @PathVariable("facteurId") UUID facteurId,
                                                @RequestBody RattachementSaisie saisie) {
        return ResponseEntity.ok(service.rattacher(id, facteurId, saisie.enjeuId()));
    }

    @Operation(summary = "Finaliser une analyse", description = "Elle passe en lecture seule.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/finalisation")
    public ResponseEntity<AnalyseDto> finaliser(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.finaliser(id));
    }

    @Operation(summary = "Dupliquer une analyse", description = "Les facteurs sont repris sans leurs enjeux.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping("/{id}/duplication")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<AnalyseDto> dupliquer(@PathVariable("id") UUID id) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.dupliquer(id));
    }
}
