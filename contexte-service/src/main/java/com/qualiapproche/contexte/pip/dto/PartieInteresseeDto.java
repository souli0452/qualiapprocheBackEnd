package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.enumeration.NaturePI;
import com.qualiapproche.contexte.pip.enumeration.Pertinence;
import com.qualiapproche.contexte.pip.enumeration.Priorite;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.enumeration.StrategieRelation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record PartieInteresseeDto(
        UUID id,
        String reference,
        String denomination,
        String acronyme,
        NaturePI nature,
        String secteurActivite,
        String pays,
        String siteWeb,
        String coordonnees,
        String interlocuteur,
        boolean confidentiel,
        Integer pouvoir,
        Integer interet,
        BigDecimal score,
        Pertinence pertinence,
        StrategieRelation strategieRelation,
        Priorite priorite,
        StatutPI statut,
        LocalDate dateProchainerRevue,
        boolean archive,
        String observations,
        LocalDateTime createdAt,
        UUID responsableId,
        UUID responsableSurveillanceId,
        String motifArchivage,
        String motifRejet) {

    public static PartieInteresseeDto de(PartieInteressee pi) {
        return new PartieInteresseeDto(
                pi.getId(), pi.getReference(), pi.getDenomination(), pi.getAcronyme(),
                pi.getNature(), pi.getSecteurActivite(), pi.getPays(), pi.getSiteWeb(),
                pi.getCoordonnees(), pi.getInterlocuteur(), pi.isConfidentiel(),
                pi.getPouvoir(), pi.getInteret(), pi.getScore(), pi.getPertinence(),
                pi.getStrategieRelation(), pi.getPriorite(), pi.getStatut(),
                pi.getDateProchainerRevue(), pi.isArchive(), pi.getObservations(), pi.getCreatedAt(),
                pi.getResponsableId(), pi.getResponsableSurveillanceId(), pi.getMotifArchivage(), pi.getMotifRejet());
    }

    public static PartieInteresseeDto deMasque(PartieInteressee pi) {
        return new PartieInteresseeDto(
                pi.getId(), pi.getReference(), pi.getDenomination(), pi.getAcronyme(),
                pi.getNature(), pi.getSecteurActivite(), pi.getPays(), pi.getSiteWeb(),
                null, null, pi.isConfidentiel(),
                pi.getPouvoir(), pi.getInteret(), pi.getScore(), pi.getPertinence(),
                pi.getStrategieRelation(), pi.getPriorite(), pi.getStatut(),
                pi.getDateProchainerRevue(), pi.isArchive(), pi.getObservations(), pi.getCreatedAt(),
                pi.getResponsableId(), pi.getResponsableSurveillanceId(), pi.getMotifArchivage(), pi.getMotifRejet());
    }
}
