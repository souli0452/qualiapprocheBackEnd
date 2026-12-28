package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.ExigencePI;
import com.qualiapproche.contexte.pip.enumeration.DomaineExigence;
import com.qualiapproche.contexte.pip.enumeration.PrioriteExigence;
import com.qualiapproche.contexte.pip.enumeration.StatutExigence;
import com.qualiapproche.contexte.pip.enumeration.TypeExigence;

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
        TypeExigence type,
        DomaineExigence domaine,
        StatutExigence statut,
        LocalDate dateEcheance,
        PrioriteExigence priorite,
        boolean arbitrageDirectionRequis,
        String motifObsolescence,
        String observations,
        LocalDateTime createdAt,
        UUID responsableExigenceId,
        String motifNonTraitement,
        String motifNonPertinence) {

    public static ExigencePIDto de(ExigencePI e) {
        return new ExigencePIDto(
                e.getId(), e.getReference(), e.getPartieInteresseeId(), e.getPartieInteresseeDenomination(),
                e.getLibelle(), e.getDescription(), e.getType(), e.getDomaine(), e.getStatut(),
                e.getDateEcheance(), e.getPriorite(), e.isArbitrageDirectionRequis(),
                e.getMotifObsolescence(), e.getObservations(), e.getCreatedAt(),
                e.getResponsableExigenceId(), e.getMotifNonTraitement(), e.getMotifNonPertinence());
    }
}
