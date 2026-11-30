package com.qualiapproche.common.dto.maitrise;

import java.time.LocalDateTime;
import java.util.UUID;

/** Une demande de modification ou de suppression de document émise par le processus (onglet « Documents », AL-08). */
public record DemandeDocumentDuProcessusDto(UUID id, String type, String etat, String documentNumero, String documentTitre,
                                            String objectif, String demandeurNom, LocalDateTime dateDemande) {
}
