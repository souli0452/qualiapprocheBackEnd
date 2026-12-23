package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.Critere;

import java.math.BigDecimal;
import java.util.List;

public record MethodeSaisie(BigDecimal seuilPertinent, BigDecimal seuilAExaminer, BigDecimal seuilPrioriteHaute,
                            List<Critere> criteres) {
}
