package com.qualiapproche.common.dto.maitrise;

import java.time.LocalDate;
import java.util.UUID;

/** Un audit du processus (onglet « Audits », alertes AL-06 et AL-07). */
public record AuditDuProcessusDto(UUID id, String reference, String typeLibelle, LocalDate dateDebutPrevue,
                                  LocalDate dateFinPrevue, String statut, boolean enRetard, Long joursDeRetard) {
}
