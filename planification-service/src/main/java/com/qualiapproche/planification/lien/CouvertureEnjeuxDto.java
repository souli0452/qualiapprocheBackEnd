package com.qualiapproche.planification.lien;

import java.util.List;

public record CouvertureEnjeuxDto(
        List<CouvertureEnjeuDto> enjeux,
        long nonCouverts,
        long importanceForteNonCouverts) {
}
