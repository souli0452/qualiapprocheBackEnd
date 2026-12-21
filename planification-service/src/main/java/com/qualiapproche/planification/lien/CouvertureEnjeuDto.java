package com.qualiapproche.planification.lien;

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
