package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.Repere;
import com.qualiapproche.contexte.enumeration.NatureRepere;

import java.util.UUID;

public record RepereDto(UUID id, NatureRepere nature, String code, String libelle, String horizon, boolean actif, int ordre) {

    public static RepereDto de(Repere r) {
        return new RepereDto(r.getId(), r.getNature(), r.getCode(), r.getLibelle(), r.getHorizon(), r.isActif(), r.getOrdre());
    }
}
