package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.enumeration.QuadrantMendelow;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.enumeration.TypePartie;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record PartieInteresseeDto(
        UUID id,
        String reference,
        String denomination,
        String acronyme,
        TypePartie typePartie,
        String secteurActivite,
        String pays,
        String siteWeb,
        String coordonnees,
        String interlocuteur,
        boolean confidentiel,
        Integer noteInfluence,
        Integer noteInteret,
        QuadrantMendelow quadrantMendelow,
        Integer scorePertinence,
        boolean pertinenteDeDroit,
        StatutPI statut,
        LocalDate dateProchainerRevue,
        String observations,
        LocalDateTime createdAt) {

    public static PartieInteresseeDto de(PartieInteressee pi) {
        return new PartieInteresseeDto(
                pi.getId(), pi.getReference(), pi.getDenomination(), pi.getAcronyme(),
                pi.getTypePartie(), pi.getSecteurActivite(), pi.getPays(), pi.getSiteWeb(),
                pi.getCoordonnees(), pi.getInterlocuteur(), pi.isConfidentiel(),
                pi.getNoteInfluence(), pi.getNoteInteret(), pi.getQuadrantMendelow(),
                pi.getScorePertinence(), pi.isPertinenteDeDroit(), pi.getStatut(),
                pi.getDateProchainerRevue(), pi.getObservations(), pi.getCreatedAt());
    }

    public static PartieInteresseeDto deMasque(PartieInteressee pi) {
        return new PartieInteresseeDto(
                pi.getId(), pi.getReference(), pi.getDenomination(), pi.getAcronyme(),
                pi.getTypePartie(), pi.getSecteurActivite(), pi.getPays(), pi.getSiteWeb(),
                null, null, pi.isConfidentiel(),
                pi.getNoteInfluence(), pi.getNoteInteret(), pi.getQuadrantMendelow(),
                pi.getScorePertinence(), pi.isPertinenteDeDroit(), pi.getStatut(),
                pi.getDateProchainerRevue(), pi.getObservations(), pi.getCreatedAt());
    }
}
