package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.Critere;
import com.qualiapproche.contexte.entities.MethodeEvaluation;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Une version de la cotation pondérée ; {@code active} dit si c'est celle des prochaines évaluations. */
public record MethodeDto(int version, boolean active, BigDecimal seuilPertinent, BigDecimal seuilAExaminer,
                         BigDecimal seuilPrioriteHaute, List<Critere> criteres, LocalDateTime publieeLe, String publieePar) {

    public static MethodeDto de(MethodeEvaluation m) {
        return new MethodeDto(m.getNumero(), m.isActive(), m.getSeuilPertinent(), m.getSeuilAExaminer(),
                m.getSeuilPrioriteHaute(), List.copyOf(m.getCriteres()), m.getCreatedAt(), m.getCurrentUserfullName());
    }
}
