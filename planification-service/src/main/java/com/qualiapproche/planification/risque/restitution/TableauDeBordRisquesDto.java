package com.qualiapproche.planification.risque.restitution;

import com.qualiapproche.planification.risque.RisqueResumeDto;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Map;

/**
 * La vue d'ensemble du module (UC-22, US-39). Chaque tuile se recalcule avec les filtres, et
 * chaque compteur renvoie au registre filtré de la même façon (le filtre à appliquer est indiqué
 * dans la description de la tuile).
 */
@Schema(description = "Tableau de bord des risques et opportunités.")
public record TableauDeBordRisquesDto(
        String filtres,
        @Schema(description = "Risques en cours : ni clos, ni rejetés, ni archivés.")
        int risquesEnCours,
        @Schema(description = "Par niveau de la criticité courante (registre : niveau=…&enCours=true) ; NON_COTE à part.")
        Map<String, Integer> parNiveau,
        @Schema(description = "Par statut (registre : statut=…).")
        Map<String, Integer> parStatut,
        @Schema(description = "Par catégorie de premier niveau, ses sous-catégories comprises (registre : categorieId=…).")
        Map<String, Integer> parCategorie,
        @Schema(description = "Risques en cours hors appétence (registre : horsAppetence=true&enCours=true).")
        int horsAppetence,
        @Schema(description = "Risques à valider qui attendent l'arbitrage de la direction.")
        int aArbitrer,
        @Schema(description = "Traitements ouverts après leur échéance.")
        int traitementsEnRetard,
        @Schema(description = "Revues de risques sous surveillance échues.")
        int revuesEchues,
        @Schema(description = "Revues dues dans les 30 jours.")
        int revuesProches,
        @Schema(description = "Risques Élevés ou Critiques à traiter, sans aucune action (US-29).")
        int elevesSansAction,
        @Schema(description = "Actions des risques en cours, et celles qui sont soldées.")
        int actionsTotal,
        int actionsSoldees,
        @Schema(description = "Taux de réalisation des actions, en pourcentage ; nul sans action.")
        Integer tauxRealisation,
        @Schema(description = "Risques dont la criticité actuelle atteint la cible, parmi ceux qui ont une cible.")
        int ciblesAtteintes,
        int avecCible,
        @Schema(description = "Opportunités par statut.")
        Map<String, Integer> opportunitesParStatut,
        @Schema(description = "Remontées de non-conformités en attente de qualification.")
        int remonteesAQualifier,
        @Schema(description = "Alertes de surveillance ouvertes.")
        int alertesOuvertes,
        @Schema(description = "Les risques en cours les plus critiques (dix au plus).")
        List<RisqueResumeDto> prioritaires,
        CartographieDto cartographie) {
}
