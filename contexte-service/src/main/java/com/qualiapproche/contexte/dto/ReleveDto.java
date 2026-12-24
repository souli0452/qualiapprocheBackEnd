package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.Releve;
import com.qualiapproche.contexte.enumeration.Tendance;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ReleveDto(UUID id, LocalDate dateReleve, String constat, Tendance tendance, String sources,
                        boolean changementSignificatif, String auteurNom, List<PreuveDto> pieces) {

    public static ReleveDto de(Releve r, List<PreuveDto> pieces) {
        return new ReleveDto(r.getId(), r.getDateReleve(), r.getConstat(), r.getTendance(), r.getSources(),
                r.isChangementSignificatif(), r.getCurrentUserfullName(), pieces);
    }
}
