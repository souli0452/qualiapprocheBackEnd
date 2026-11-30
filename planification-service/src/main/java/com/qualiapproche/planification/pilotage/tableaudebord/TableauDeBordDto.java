package com.qualiapproche.planification.pilotage.tableaudebord;

import com.qualiapproche.planification.pilotage.alerte.AlerteDto;
import com.qualiapproche.planification.pilotage.calcul.Tendance;
import com.qualiapproche.planification.pilotage.indicateur.SensPerformance;
import com.qualiapproche.planification.pilotage.processus.ProcessusPiloteDto;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Le tableau de bord d'un processus pour une fenêtre de suivi (UC-02) : zones Z1 à Z6. Les actions
 * et la maîtrise (Z7) ont leur propre lecture.
 */
@Schema(description = "Tableau de bord du processus pour une période de suivi.")
public record TableauDeBordDto(
        @Schema(description = "Z1 — le processus.") ProcessusPiloteDto processus,
        UUID exerciceId,
        String exerciceLibelle,
        FenetreDto fenetre,
        @Schema(description = "Z1 — indice de performance ; vide si la couverture est insuffisante.") BigDecimal indice,
        @Schema(description = "VERT, ORANGE ou ROUGE, selon les seuils des réglages ; vide sans indice.") String couleurIndice,
        BigDecimal couverturePct,
        int couvertureMinimalePct,
        @Schema(description = "Vrai si des indicateurs attendus ne sont pas renseignés.") boolean mesurePartielle,
        @Schema(description = "Z2 — cartes de synthèse.") Synthese synthese,
        @Schema(description = "Z3 — alertes actives, de la plus grave à la moins grave, au plus le nombre des réglages.")
        List<AlerteDto> alertes,
        @Schema(description = "Z4 — objectifs et leur état.") List<ObjectifSituation> objectifs,
        @Schema(description = "Z5 — indicateurs.") List<IndicateurSituation> indicateurs,
        @Schema(description = "Z6 — l'indice mois par mois jusqu'à la fenêtre.") List<PointDIndice> courbeIndice,
        @Schema(description = "Z6 — les valeurs validées de chaque indicateur jusqu'à la fenêtre.") List<Serie> series) {

    public record Synthese(int nbObjectifs, int nbObjectifsAtteints, int nbIndicateurs, int nbIndicateursAtteints,
                           int nbMesuresEnRetard) {
    }

    public record ObjectifSituation(UUID id, String code, String intitule, StatutDto statut, BigDecimal score,
                                    boolean mesurePartielle, int nbIndicateurs, int nbIndicateursMesures) {
    }

    public record IndicateurSituation(UUID id, String code, String intitule, String objectifCode, String uniteSymbole,
                                      SensPerformance sens, int poids, BigDecimal cible, BigDecimal seuilCritique,
                                      String periodeLibelle, LocalDate periodeFin, BigDecimal valeur, BigDecimal ecart,
                                      BigDecimal tauxAtteinte, Tendance tendance,
                                      @Schema(description = "La tendance lue selon le sens : vrai si c'est une progression.")
                                      Boolean progression, StatutDto statut) {
    }

    public record PointDIndice(String libelle, LocalDate fin, BigDecimal indice, BigDecimal couverturePct) {
    }

    public record Serie(UUID indicateurId, String code, List<PointDeSerie> points) {
    }

    public record PointDeSerie(LocalDate debut, LocalDate fin, BigDecimal valeur, String statut) {
    }
}
