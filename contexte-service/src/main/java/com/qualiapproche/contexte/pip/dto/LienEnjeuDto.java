package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.LienEnjeu;
import com.qualiapproche.contexte.pip.enumeration.NatureLienEnjeu;

import java.util.UUID;

public record LienEnjeuDto(
        UUID id,
        UUID partieInteresseeId,
        UUID enjeuId,
        String enjeuLibelle,
        String enjeuCategorie,
        NatureLienEnjeu nature,
        String impact,
        boolean actif) {

    public static LienEnjeuDto de(LienEnjeu l) {
        return new LienEnjeuDto(
                l.getId(), l.getPartieInteresseeId(), l.getEnjeuId(), l.getEnjeuLibelle(),
                l.getEnjeuCategorie(), l.getNature(), l.getImpact(), l.isActif());
    }
}
