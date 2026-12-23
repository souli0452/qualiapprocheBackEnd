package com.qualiapproche.planification.entities;

import com.qualiapproche.planification.enumeration.Acceptabilite;
import com.qualiapproche.planification.enumeration.NiveauCriticite;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Ce que la direction attend d'un niveau de criticité (US-06, US-20) : son acceptabilité, la
 * décision attendue et qui la prend. Les délais de traitement et de revue du niveau restent dans
 * les réglages.
 */
@Getter
@Embeddable
@NoArgsConstructor
@AllArgsConstructor
public class RegleDeNiveau {

    @Enumerated(EnumType.STRING)
    @Column(name = "niveau", nullable = false, length = 10)
    private NiveauCriticite niveau;

    @Enumerated(EnumType.STRING)
    @Column(name = "acceptabilite", nullable = false, length = 15)
    private Acceptabilite acceptabilite;

    @Column(name = "decision_attendue", nullable = false, length = 255)
    private String decisionAttendue;

    @Column(name = "decideur", nullable = false, length = 100)
    private String decideur;
}
