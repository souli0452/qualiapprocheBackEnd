package com.qualiapproche.contexte.pip.controller;

import com.qualiapproche.contexte.pip.dto.StatPertinenceDto;
import com.qualiapproche.contexte.pip.dto.TableauBordPIDto;
import com.qualiapproche.contexte.pip.service.StatistiquesPI;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/pip/statistiques")
@Tag(name = "PIP - Statistiques & tableau de bord")
public class StatistiquesPIController {

    private final StatistiquesPI statistiquesPI;

    public StatistiquesPIController(StatistiquesPI statistiquesPI) {
        this.statistiquesPI = statistiquesPI;
    }

    @GetMapping("/tableau-bord")
    @PreAuthorize("@perm.detient('" + PermissionsPIP.PI_READ + "')")
    @Operation(summary = "Tableau de bord complet des parties intéressées et exigences")
    public TableauBordPIDto tableauBord() {
        return statistiquesPI.calculerTableauBord();
    }

    @GetMapping("/top-pertinentes")
    @PreAuthorize("@perm.detient('" + PermissionsPIP.PI_READ + "')")
    @Operation(summary = "Top N des PI les plus pertinentes par score")
    public List<StatPertinenceDto> topPertinentes(
            @RequestParam(defaultValue = "10") int limit) {
        return statistiquesPI.topPertinentes(limit);
    }

    @GetMapping("/a-reexaminer")
    @PreAuthorize("@perm.detient('" + PermissionsPIP.PI_READ + "')")
    @Operation(summary = "PI en attente de réexamen (statut A_REEXAMINER ou revue échue)")
    public List<StatPertinenceDto> piAReexaminer() {
        return statistiquesPI.piAReexaminer();
    }
}
