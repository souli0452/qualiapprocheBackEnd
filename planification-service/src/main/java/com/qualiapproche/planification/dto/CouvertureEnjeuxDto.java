package com.qualiapproche.planification.dto;

import java.util.List;

public record CouvertureEnjeuxDto(
        List<CouvertureEnjeuDto> enjeux,
        long nonCouverts,
        long importanceForteNonCouverts) {
}
