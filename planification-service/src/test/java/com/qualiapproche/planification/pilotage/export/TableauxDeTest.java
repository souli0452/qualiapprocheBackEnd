package com.qualiapproche.planification.pilotage.export;

import com.qualiapproche.planification.pilotage.alerte.AlerteDto;
import com.qualiapproche.planification.pilotage.alerte.ObjetCible;
import com.qualiapproche.planification.pilotage.alerte.StatutAlerte;
import com.qualiapproche.planification.pilotage.calcul.Tendance;
import com.qualiapproche.planification.pilotage.calcul.TypeFenetre;
import com.qualiapproche.planification.pilotage.indicateur.SensPerformance;
import com.qualiapproche.planification.pilotage.processus.ProcessusPiloteDto;
import com.qualiapproche.planification.pilotage.processus.RoleSurLeProcessus;
import com.qualiapproche.planification.pilotage.tableaudebord.FenetreDto;
import com.qualiapproche.planification.pilotage.tableaudebord.StatutDto;
import com.qualiapproche.planification.pilotage.tableaudebord.TableauDeBordDto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Un tableau de bord d'exemple, tel que le service le rend, pour les tests de l'export. */
final class TableauxDeTest {

    static final UUID PROCESSUS = UUID.randomUUID();

    private TableauxDeTest() {
    }

    static TableauDeBordDto tableau(BigDecimal indice) {
        StatutDto atteint = new StatutDto("ATTEINT", "Atteint", "#16a34a");
        StatutDto nonAtteint = new StatutDto("NON_ATTEINT", "Non atteint", "#dc2626");
        LocalDate debut = LocalDate.of(2026, 10, 1);
        LocalDate fin = LocalDate.of(2026, 10, 31);
        return new TableauDeBordDto(
                new ProcessusPiloteDto(PROCESSUS, "GSI", "Gestion des systèmes d'information", "Support", RoleSurLeProcessus.PILOTE),
                UUID.randomUUID(), "Exercice 2026", new FenetreDto("MOIS:2026-10-01", TypeFenetre.MOIS, "Oct. 2026", debut, fin),
                indice, indice == null ? null : "VERT", new BigDecimal("66.7"), 50, indice == null,
                new TableauDeBordDto.Synthese(2, 1, 3, 2, 1),
                List.of(new AlerteDto(UUID.randomUUID(), "AL-01", "Seuil critique", "CRITIQUE", "Critique", "#dc2626", 1,
                        ObjetCible.INDICATEUR, UUID.randomUUID(), "IND-GSI-05 au-delà du seuil critique depuis 2 périodes.",
                        "Déclarer une NC", LocalDateTime.now(), StatutAlerte.ACTIVE, null, null, null)),
                List.of(new TableauDeBordDto.ObjectifSituation(UUID.randomUUID(), "OBJ-GSI-01", "Réduire les incidents", atteint,
                        new BigDecimal("100"), false, 2, 2)),
                List.of(new TableauDeBordDto.IndicateurSituation(UUID.randomUUID(), "IND-GSI-05", "Disponibilité", "OBJ-GSI-01", "%",
                        SensPerformance.MAXIMISER, 2, new BigDecimal("98"), new BigDecimal("95"), "Oct. 2026", fin,
                        new BigDecimal("90"), new BigDecimal("-8"), new BigDecimal("91.8"), Tendance.BAISSE, false, nonAtteint)),
                List.of(new TableauDeBordDto.PointDIndice("Oct. 2026", fin, indice, new BigDecimal("66.7"))),
                List.of(new TableauDeBordDto.Serie(UUID.randomUUID(), "IND-GSI-05",
                        List.of(new TableauDeBordDto.PointDeSerie(debut, fin, new BigDecimal("90"), "NON_ATTEINT")))));
    }
}
