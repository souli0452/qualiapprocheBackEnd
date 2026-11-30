package com.qualiapproche.common.dto.maitrise;

import java.time.LocalDate;
import java.util.UUID;

/** Une action d'un plan d'action d'une NC du processus (onglet « Plans d'action », alerte AL-05). */
public record PlanActionDuProcessusDto(UUID id, UUID nonConformiteId, String numeroNc, String action,
                                       String responsableNom, LocalDate dateEcheance, String statut, boolean soldee) {
}
