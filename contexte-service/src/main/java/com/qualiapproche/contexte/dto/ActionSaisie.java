package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.FrequenceSuivi;
import com.qualiapproche.contexte.enumeration.MethodeVerification;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.TypeActionEnjeu;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** La saisie d'une action ; elle la remplace en entier. Un intitulé suffit au brouillon. */
public record ActionSaisie(String intitule, String description, TypeActionEnjeu typeAction, UUID processusId, Priorite priorite,
                           UUID responsableId, String contributeurs, LocalDate dateDebutPrevue, LocalDate dateEcheance,
                           String ressourcesHumaines, String ressourcesMaterielles, String ressourcesExternes,
                           BigDecimal budgetEstime, String critereEfficacite, String valeurCible,
                           MethodeVerification methodeVerification, LocalDate dateVerificationPrevue,
                           String moyensSurveillance, FrequenceSuivi frequenceSuivi) {
}
