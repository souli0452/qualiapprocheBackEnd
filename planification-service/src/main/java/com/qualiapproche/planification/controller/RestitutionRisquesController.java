package com.qualiapproche.planification.controller;

import com.qualiapproche.common.annotation.RequirePermissions;
import com.qualiapproche.planification.dto.CartographieDto;
import com.qualiapproche.planification.dto.FiltreRisques;
import com.qualiapproche.planification.dto.TableauDeBordRisquesDto;
import com.qualiapproche.planification.enumeration.NiveauCriticite;
import com.qualiapproche.planification.enumeration.StatutRisque;
import com.qualiapproche.planification.enumeration.TypeCotation;
import com.qualiapproche.planification.service.CartographieService;
import com.qualiapproche.planification.service.TableauDeBordRisquesService;
import com.qualiapproche.planification.utils.PermissionsRisques;
import com.qualiapproche.planification.utils.UrlsRisques;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** La cartographie (UC-10) et le tableau de bord (UC-22) : se lisent avec le registre. */
@RestController
@RequiredArgsConstructor
@RequestMapping(UrlsRisques.RISQUES)
@Tag(name = "Risques — cartographie et tableau de bord")
@RequirePermissions(read = {PermissionsRisques.LECTURE, PermissionsRisques.GESTION})
public class RestitutionRisquesController {

    private final CartographieService cartographies;
    private final TableauDeBordRisquesService tableaux;

    @Operation(summary = "La cartographie",
            description = "Matrice des risques en cours selon la cotation choisie, et répartition par processus. "
                    + "Un clic sur une case ouvre le registre avec probabilite, gravite et vue.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/cartographie")
    public ResponseEntity<CartographieDto> cartographie(
            @RequestParam(value = "processusId", required = false) UUID processusId,
            @RequestParam(value = "categorieId", required = false) UUID categorieId,
            @RequestParam(value = "statut", required = false) StatutRisque statut,
            @RequestParam(value = "vue", required = false) TypeCotation vue,
            @RequestParam(value = "niveau", required = false) NiveauCriticite niveau) {
        return ResponseEntity.ok(cartographies.cartographie(
                new FiltreRisques(processusId, statut, false, categorieId, niveau, vue, null, null, null, true, null)));
    }

    @Operation(summary = "Le tableau de bord", description = "Tuiles, répartitions et cartographie, recalculées avec les filtres.")
    @PreAuthorize("@perm.canRead(this)")
    @GetMapping("/tableau-de-bord")
    public ResponseEntity<TableauDeBordRisquesDto> tableauDeBord(
            @RequestParam(value = "processusId", required = false) UUID processusId,
            @RequestParam(value = "categorieId", required = false) UUID categorieId) {
        return ResponseEntity.ok(tableaux.tableauDeBord(
                new FiltreRisques(processusId, null, false, categorieId, null, null, null, null, null, true, null)));
    }
}
