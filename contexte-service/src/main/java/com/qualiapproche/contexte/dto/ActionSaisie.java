package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.FrequenceSuivi;
import com.qualiapproche.contexte.enumeration.MethodeVerification;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.TypeActionEnjeu;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** La saisie d'une action ; elle la remplace en entier. Un intitulé suffit au brouillon. */
public record ActionSaisie(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 200, example = "Raccorder la facturation électronique")
        String intitule,
        @Schema(description = "Exigé pour engager l'action.", maxLength = 2000)
        String description,
        @Schema(description = "Exigé pour engager l'action.")
        TypeActionEnjeu typeAction,
        @Schema(description = "Le processus qui la met en œuvre. Exigé pour engager l'action.")
        UUID processusId,
        @Schema(description = "Celle de l'enjeu si elle est absente.")
        Priorite priorite,
        @Schema(description = "Exigé pour engager l'action.")
        UUID responsableId,
        @Schema(description = "Informés, sans rôle dans le circuit.", maxLength = 500)
        String contributeurs,
        @Schema(description = "Exigé pour engager l'action.")
        LocalDate dateDebutPrevue,
        @Schema(description = "Au plus tôt le jour du début. Absente, elle suit la priorité de l'enjeu : 3, 6 ou 12 mois après le début.")
        LocalDate dateEcheance,
        @Schema(description = "Une ressource au moins, ou un budget, est exigée pour engager l'action.", maxLength = 2000)
        String ressourcesHumaines,
        @Schema(maxLength = 2000)
        String ressourcesMaterielles,
        @Schema(maxLength = 2000)
        String ressourcesExternes,
        @Schema(description = "En FCFA.", minimum = "0")
        BigDecimal budgetEstime,
        @Schema(description = "Exigé pour engager l'action.", maxLength = 2000)
        String critereEfficacite,
        @Schema(maxLength = 100)
        String valeurCible,
        @Schema(description = "Exigé pour engager l'action.")
        MethodeVerification methodeVerification,
        @Schema(description = "Au plus tôt le jour de l'échéance. Exigé pour engager l'action.")
        LocalDate dateVerificationPrevue,
        @Schema(description = "Exigé pour engager l'action.", maxLength = 2000)
        String moyensSurveillance,
        @Schema(description = "Exigé pour engager l'action.")
        FrequenceSuivi frequenceSuivi) {
}
