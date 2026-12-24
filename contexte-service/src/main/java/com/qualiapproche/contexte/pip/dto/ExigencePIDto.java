package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.ExigencePI;
import com.qualiapproche.contexte.pip.enumeration.NatureExigence;
import com.qualiapproche.contexte.pip.enumeration.StatutExigence;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record ExigencePIDto(
        UUID id,
        String reference,
        UUID partieInteresseeId,
        String partieInteresseeDenomination,
        String libelle,
        String description,
        NatureExigence nature,
        StatutExigence statut,
        LocalDate dateEcheance,
        Integer priorite,
        boolean arbitrageDirectionRequis,
        String motifObsolescence,
        String observations,
        LocalDateTime createdAt) {

    public static ExigencePIDto de(ExigencePI e) {
        return new ExigencePIDto(
                e.getId(), e.getReference(), e.getPartieInteresseeId(), e.getPartieInteresseeDenomination(),
                e.getLibelle(), e.getDescription(), e.getNature(), e.getStatut(), e.getDateEcheance(),
                e.getPriorite(), e.isArbitrageDirectionRequis(), e.getMotifObsolescence(),
                e.getObservations(), e.getCreatedAt());
    }
}
