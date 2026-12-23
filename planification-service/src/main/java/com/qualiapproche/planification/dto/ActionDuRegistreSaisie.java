package com.qualiapproche.planification.dto;

import java.time.LocalDate;
import java.util.UUID;

/** La saisie d'une action ; elle la remplace en entier. Sans processus, celui du dossier est retenu. */
public record ActionDuRegistreSaisie(String intitule, String description, UUID processusId, UUID responsableId,
                                     LocalDate dateEcheance, String critereEfficacite) {
}
