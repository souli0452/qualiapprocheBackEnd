package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.FiltreRisques;
import com.qualiapproche.planification.dto.JournalDto;
import com.qualiapproche.planification.dto.ListesDto;
import com.qualiapproche.planification.dto.ReouvertureSaisie;
import com.qualiapproche.planification.dto.RisqueDto;
import com.qualiapproche.planification.dto.RisqueResumeDto;
import com.qualiapproche.planification.dto.RisqueSaisie;
import com.qualiapproche.planification.enumeration.NiveauCriticite;
import com.qualiapproche.planification.enumeration.StatutRisque;
import com.qualiapproche.planification.enumeration.TypeCotation;
import com.qualiapproche.planification.service.RisqueService;
import com.qualiapproche.planification.utils.PermissionsRisques;
import com.qualiapproche.planification.utils.UrlsRisques;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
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
 * Le registre des risques. Se lit avec {@code RSK_READ} ; un risque se déclare et sa fiche se
 * complète avec {@code RSK_SUBMIT}, et le service vérifie ensuite qui peut modifier quelle fiche.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsRisques.RISQUES)
@Tag(name = "Risques — registre")
@RequirePermissions(
        create = {PermissionsRisques.SOUMISSION, PermissionsRisques.GESTION},
        update = {PermissionsRisques.SOUMISSION, PermissionsRisques.COTATION, PermissionsRisques.GESTION},
        read = {PermissionsRisques.LECTURE, PermissionsRisques.GESTION}
)
public class RisqueController {

    private final RisqueService service;

    @Operation(summary = "Le registre (paginé)",
            description = "Les risques de la direction, filtrés par processus ou statut ; les archivés avec archives=true. "
                    + "Paginé en base : page (défaut 0), size (défaut 10), sort (défaut reference,desc).")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping
    public ResponseEntity<Page<RisqueResumeDto>> registre(
            @RequestParam(value = "processusId", required = false) UUID processusId,
            @RequestParam(value = "statut", required = false) StatutRisque statut,
            @RequestParam(value = "archives", defaultValue = "false") boolean archives,
            @Parameter(description = "Catégorie paramétrée ; ses sous-catégories sont retenues avec elle.")
            @RequestParam(value = "categorieId", required = false) UUID categorieId,
            @Parameter(description = "Niveau de la cotation regardée (tuile « Critique » du tableau de bord).")
            @RequestParam(value = "niveau", required = false) NiveauCriticite niveau,
            @Parameter(description = "Cotation regardée : ACTUELLE (la courante, par défaut), BRUTE ou CIBLE.")
            @RequestParam(value = "vue", required = false) TypeCotation vue,
            @Parameter(description = "Case de la cartographie : probabilité.")
            @RequestParam(value = "probabilite", required = false) Integer probabilite,
            @Parameter(description = "Case de la cartographie : gravité.")
            @RequestParam(value = "gravite", required = false) Integer gravite,
            @RequestParam(value = "horsAppetence", required = false) Boolean horsAppetence,
            @Parameter(description = "Vrai : seulement les risques ni clos ni rejetés.")
            @RequestParam(value = "enCours", defaultValue = "false") boolean enCours,
            @Parameter(description = "Seulement les risques rattachés à ce périmètre d'analyse.")
            @RequestParam(value = "perimetreId", required = false) UUID perimetreId,
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(service.registre(new FiltreRisques(processusId, statut, archives, categorieId, niveau, vue,
                probabilite, gravite, horsAppetence, enCours, perimetreId), pageable));
    }

    @Operation(summary = "Les listes du module", description = "Statuts, sources, options de traitement, types de cotation, niveaux.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/listes")
    public ResponseEntity<ListesDto> listes() {
        return ResponseEntity.ok(ListesDto.toutes());
    }

    @Operation(summary = "La fiche risque", description = "Avec ses trois criticités et ce qui manque pour la soumettre.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}")
    public ResponseEntity<RisqueDto> lire(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.lire(id));
    }

    @Operation(summary = "L'historique du risque", description = "Créations, modifications, décisions et archivages, du plus récent au plus ancien.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/{id}/historique")
    public ResponseEntity<List<JournalDto>> historique(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.historique(id));
    }

    @Operation(summary = "Déclarer un risque", description = "Créé au brouillon, avec sa référence R-AAAA-NNN.")
    @PreAuthorize("@perm.canCreate(this)")
    @PostMapping
    public ResponseEntity<RisqueDto> creer(@RequestBody RisqueSaisie saisie) {
        return ResponseEntity.ok(service.creer(saisie));
    }

    @Operation(summary = "Modifier la fiche",
            description = "Par le responsable, le déclarant au brouillon, ou le gestionnaire. Chaque champ modifié passe au journal.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PutMapping("/{id}")
    public ResponseEntity<RisqueDto> modifier(@PathVariable("id") UUID id, @RequestBody RisqueSaisie saisie) {
        return ResponseEntity.ok(service.modifier(id, saisie));
    }

    @Operation(summary = "Archiver un risque", description = "Réservé à RSK_MANAGE ; le risque reste consultable mais ne se modifie plus.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/archivage")
    public ResponseEntity<RisqueDto> archiver(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.archiver(id));
    }

    @Operation(summary = "Désarchiver un risque", description = "Réservé à RSK_MANAGE ; restaure sa visibilité sans changer son statut.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/desarchivage")
    public ResponseEntity<RisqueDto> desarchiver(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(service.desarchiver(id));
    }

    @Operation(summary = "Rouvrir un risque",
            description = "Par le gestionnaire des risques (RSK_MANAGE), motif obligatoire : un risque sous surveillance "
                    + "ou clos repart en réévaluation dans une nouvelle instance du circuit de revue.")
    @PreAuthorize("@perm.canUpdate(this)")
    @PostMapping("/{id}/reouverture")
    public ResponseEntity<RisqueDto> rouvrir(@PathVariable("id") UUID id, @RequestBody ReouvertureSaisie saisie) {
        return ResponseEntity.ok(service.rouvrir(id, saisie));
    }
}
