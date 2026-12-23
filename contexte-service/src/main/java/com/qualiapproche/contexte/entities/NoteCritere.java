package com.qualiapproche.contexte.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** La note d'un critère, avec le libellé et le poids du jour : la version peut changer, l'évaluation reste lisible. */
@Embeddable
public record NoteCritere(@Column(name = "code", nullable = false, length = 20) String code,
                          @Column(name = "libelle", nullable = false, length = 150) String libelle,
                          @Column(name = "poids", nullable = false) int poids,
                          @Column(name = "note", nullable = false) int note) {
}
