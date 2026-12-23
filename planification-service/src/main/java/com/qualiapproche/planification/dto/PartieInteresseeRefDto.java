package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.entities.PartieInteresseeRef;
import com.qualiapproche.planification.enumeration.ImportanceContexte;

import java.time.Instant;

public record PartieInteresseeRefDto(
        String idExterne,
        String libelle,
        ImportanceContexte influence,
        String source,
        Instant synchroniseLe) {

    public static PartieInteresseeRefDto de(PartieInteresseeRef ref) {
        return new PartieInteresseeRefDto(ref.getIdExterne(), ref.getLibelle(), ref.getInfluence(), ref.getSource(),
                ref.getSynchroniseLe());
    }
}
