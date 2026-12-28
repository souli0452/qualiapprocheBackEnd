package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.ReleveEcoute;
import com.qualiapproche.contexte.enumeration.CanalEchange;
import com.qualiapproche.contexte.enumeration.NiveauSatisfaction;
import com.qualiapproche.contexte.enumeration.StatutReleveEcoute;
import com.qualiapproche.contexte.enumeration.TypeInteraction;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record ReleveEcouteDto(
        UUID id,
        String reference,
        UUID partieInteresseeId,
        String partieInteresseeDenomination,
        LocalDate dateReleve,
        TypeInteraction typeInteraction,
        CanalEchange canal,
        UUID animateurId,
        String participantsIds,
        String participantsNoms,
        String synthese,
        NiveauSatisfaction satisfactionPercue,
        String signaux,
        String suites,
        StatutReleveEcoute statut,
        LocalDateTime archiveLe,
        LocalDateTime createdAt) {

    public static ReleveEcouteDto de(ReleveEcoute r) {
        return new ReleveEcouteDto(
                r.getId(), r.getReference(), r.getPartieInteresseeId(), r.getPartieInteresseeDenomination(),
                r.getDateReleve(), r.getTypeInteraction(), r.getCanal(), r.getAnimateurId(),
                r.getParticipantsIds(), r.getParticipantsNoms(), r.getSynthese(), r.getSatisfactionPercue(),
                r.getSignaux(), r.getSuites(), r.getStatut(), r.getArchiveLe(), r.getCreatedAt());
    }
}
