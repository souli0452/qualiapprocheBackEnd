package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.FrequenceMesure;
import com.qualiapproche.planification.enumeration.OrigineDonnee;
import com.qualiapproche.planification.enumeration.SensPerformance;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Le formulaire « Nouvel indicateur » / « Modifier » ; le code est attribué. */
@Schema(description = "Saisie d'un indicateur de performance.")
public record IndicateurSaisie(
        @Schema(example = "Taux de disponibilité des applications")
        String intitule,
        @Schema(description = "Ce que mesure l'indicateur.")
        String definition,
        @Schema(description = "La formule, en texte.", example = "Heures disponibles / heures ouvrées × 100")
        String modeCalcul,
        String sourceDonnees,
        @Schema(description = "Objectif de rattachement. À la création, celui du chemin ; à la modification, "
                + "un autre objectif actif du même processus et du même exercice.")
        UUID objectifId,
        UUID uniteMesureId,
        SensPerformance sens,
        FrequenceMesure frequence,
        @Schema(description = "Poids dans l'indice, de 1 à 3.", example = "2")
        int poids,
        OrigineDonnee origine,
        @Schema(example = "98")
        BigDecimal cible,
        @Schema(description = "Sous la cible pour un indicateur à maximiser, au-dessus pour un indicateur à minimiser.", example = "95")
        BigDecimal seuilCritique,
        @Schema(description = "Délai de saisie en jours après la fin de période ; vide, celui des réglages.")
        Integer delaiSaisieJours,
        boolean preuveObligatoire,
        @Schema(description = "Responsable de la mesure : identifiant Keycloak.")
        String responsableMesureId,
        @Schema(description = "Mise en suivi, dans l'exercice ; vide, le début de l'exercice.")
        LocalDate dateActivation,
        @Schema(description = "Double validation : après le pilote, une autorité de validation confirme les résultats. "
                + "Vide : non.")
        Boolean doubleValidation,
        @Schema(description = "À double validation, la personne qui confirme les résultats (SG, DG…) : identifiant Keycloak. "
                + "Obligatoire si double validation ; ignoré sinon. Ne peut pas être le pilote.")
        String autoriteValidationId) {
}
