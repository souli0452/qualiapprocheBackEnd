package com.qualiapproche.contexte.controller;

import com.qualiapproche.contexte.dto.StatPertinenceDto;
import com.qualiapproche.contexte.dto.TableauBordPIDto;
import com.qualiapproche.contexte.service.StatistiquesPI;
import com.qualiapproche.contexte.utils.PermissionsPartiesInteressees;
import com.qualiapproche.contexte.utils.UrlsPIP;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Les chiffres du registre des parties intéressées. */
@Tag(name = "Parties intéressées — tableau de bord")
@RestController
@RequestMapping(UrlsPIP.STATISTIQUES)
@RequiredArgsConstructor
public class StatistiquesPIController {

    private final StatistiquesPI statistiquesPI;

    @GetMapping("/tableau-bord")
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.LECTURE + "')")
    @Operation(summary = "Tableau de bord complet des parties intéressées et exigences")
    public TableauBordPIDto tableauBord() {
        return statistiquesPI.calculerTableauBord();
    }

    @GetMapping("/top-pertinentes")
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.LECTURE + "')")
    @Operation(summary = "Top N des PI les plus pertinentes par score")
    public List<StatPertinenceDto> topPertinentes(
            @RequestParam(defaultValue = "10") int limit) {
        return statistiquesPI.topPertinentes(limit);
    }

    @GetMapping("/a-reexaminer")
    @PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.LECTURE + "')")
    @Operation(summary = "PI en attente de réexamen (statut A_REEXAMINER ou revue échue)")
    public List<StatPertinenceDto> piAReexaminer() {
        return statistiquesPI.piAReexaminer();
    }
}
