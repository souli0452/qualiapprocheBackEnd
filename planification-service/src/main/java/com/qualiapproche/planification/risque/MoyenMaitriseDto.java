package com.qualiapproche.planification.risque;

import java.time.LocalDateTime;
import java.util.UUID;

/** Un moyen de maîtrise existant, tel que la fiche et le nœud papillon l'affichent. */
public record MoyenMaitriseDto(
        UUID id,
        String intitule,
        ValeurDto type,
        ValeurDto efficacite,
        String documentReference,
        String description,
        String creePar,
        LocalDateTime creeLe,
        long version) {

    static MoyenMaitriseDto de(MoyenMaitrise m) {
        return new MoyenMaitriseDto(m.getId(), m.getIntitule(), ValeurDto.de(m.getType()), ValeurDto.de(m.getEfficacite()),
                m.getDocumentReference(), m.getDescription(), m.getCurrentUserfullName(), m.getCreatedAt(), m.getVersion());
    }
}
