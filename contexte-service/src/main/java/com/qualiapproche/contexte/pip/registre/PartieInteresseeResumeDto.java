package com.qualiapproche.contexte.pip.registre;

import java.util.UUID;

public record PartieInteresseeResumeDto(
        UUID id,
        String reference,
        String denomination,
        String acronyme,
        TypePartie typePartie,
        StatutPI statut,
        QuadrantMendelow quadrant,
        Integer scorePertinence) {

    public static PartieInteresseeResumeDto de(PartieInteressee pi) {
        return new PartieInteresseeResumeDto(
                pi.getId(), pi.getReference(), pi.getDenomination(), pi.getAcronyme(),
                pi.getTypePartie(), pi.getStatut(), pi.getQuadrantMendelow(), pi.getScorePertinence());
    }
}
