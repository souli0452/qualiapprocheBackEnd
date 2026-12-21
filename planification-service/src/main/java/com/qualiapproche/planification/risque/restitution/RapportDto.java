package com.qualiapproche.planification.risque.restitution;

import com.qualiapproche.planification.risque.ValeurDto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Un rapport édité, prêt à télécharger ou en échec avec sa raison. */
public record RapportDto(
        UUID id,
        ValeurDto rapport,
        String format,
        String filtres,
        LocalDate du,
        LocalDate au,
        String statut,
        String demandePar,
        String nomFichier,
        Long tailleOctets,
        String erreur,
        LocalDateTime genereLe,
        LocalDateTime demandeLe) {

    static RapportDto de(RapportRisques r) {
        return new RapportDto(r.getId(), ValeurDto.de(r.getRapport()), r.getFormat().name(), r.getFiltres(),
                r.getPeriodeDebut(), r.getPeriodeFin(), r.getStatut().name(), r.getDemandeParNom(), r.getNomFichier(),
                r.getTailleOctets(), r.getErreur(), r.getGenereLe(), r.getCreatedAt());
    }
}
