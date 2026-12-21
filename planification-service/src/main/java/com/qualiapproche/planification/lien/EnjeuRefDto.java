package com.qualiapproche.planification.lien;

import java.time.Instant;

public record EnjeuRefDto(
        String idExterne,
        String libelle,
        TypeEnjeu type,
        OrientationEnjeu orientation,
        ImportanceContexte importance,
        String source,
        Instant synchroniseLe) {

    public static EnjeuRefDto de(EnjeuRef ref) {
        return new EnjeuRefDto(ref.getIdExterne(), ref.getLibelle(), ref.getType(), ref.getOrientation(),
                ref.getImportance(), ref.getSource(), ref.getSynchroniseLe());
    }
}
