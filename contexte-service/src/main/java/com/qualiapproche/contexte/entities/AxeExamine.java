package com.qualiapproche.contexte.entities;

import com.qualiapproche.contexte.enumeration.AxeClimat;
import com.qualiapproche.contexte.enumeration.ConclusionAxe;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Embeddable
public record AxeExamine(@Enumerated(EnumType.STRING) @Column(name = "axe", nullable = false, length = 10) AxeClimat axe,
                         @Enumerated(EnumType.STRING) @Column(name = "conclusion", nullable = false, length = 15) ConclusionAxe conclusion,
                         @Column(name = "commentaire", columnDefinition = "text") String commentaire) {
}
