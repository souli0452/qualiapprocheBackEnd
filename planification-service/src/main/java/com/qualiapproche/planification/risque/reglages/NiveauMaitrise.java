package com.qualiapproche.planification.risque.reglages;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Un niveau de maîtrise des moyens existants et son coefficient, de 0 (aucune maîtrise) à 1
 * (maîtrise totale) : la règle P × G × (1 − maîtrise) en tient compte (UC-03, étape 4).
 */
@Getter
@Embeddable
@NoArgsConstructor
@AllArgsConstructor
public class NiveauMaitrise {

    @Column(name = "rang", nullable = false)
    private int rang;

    @Column(name = "libelle", nullable = false, length = 100)
    private String libelle;

    @Column(name = "coefficient", nullable = false)
    private double coefficient;
}
