package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.ImportanceContexte;
import com.qualiapproche.planification.enumeration.OrientationEnjeu;
import com.qualiapproche.planification.enumeration.TypeEnjeu;

import java.util.List;
import java.util.UUID;

public record CouvertureEnjeuDto(
        UUID enjeuId,
        String idExterne,
        String libelle,
        TypeEnjeu type,
        OrientationEnjeu orientation,
        ImportanceContexte importance,
        String source,
        boolean couvert,
        List<LienContexteDto> liens) {
}
