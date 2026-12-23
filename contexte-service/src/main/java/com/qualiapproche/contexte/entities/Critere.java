package com.qualiapproche.contexte.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Un critère de la cotation pondérée. */
@Embeddable
public record Critere(@Column(name = "code", nullable = false, length = 20) String code,
                      @Column(name = "libelle", nullable = false, length = 150) String libelle,
                      @Column(name = "poids", nullable = false) int poids,
                      @Column(name = "aide", columnDefinition = "text") String aide) {
}
