package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.entities.RattachementRemontee;

import java.time.Instant;
import java.util.UUID;

public record RattachementRemonteeDto(
        UUID id,
        UUID risqueId,
        UUID nonConformiteId,
        String numeroNc,
        String cause,
        Instant rattacheLe) {

    static RattachementRemonteeDto de(RattachementRemontee rattachement) {
        return new RattachementRemonteeDto(rattachement.getId(), rattachement.getRisqueId(),
                rattachement.getNonConformiteId(), rattachement.getNumeroNc(), rattachement.getCause(),
                rattachement.getRattacheLe());
    }
}
