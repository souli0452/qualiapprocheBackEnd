package com.qualiapproche.planification.risque.reglages;

import com.qualiapproche.planification.risque.NiveauCriticite;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Une case de la matrice personnalisée : le niveau qu'elle donne à une probabilité et une gravité. */
@Getter
@Embeddable
@NoArgsConstructor
@AllArgsConstructor
public class CelluleMatrice {

    @Column(name = "probabilite", nullable = false)
    private int probabilite;

    @Column(name = "gravite", nullable = false)
    private int gravite;

    @Enumerated(EnumType.STRING)
    @Column(name = "niveau", nullable = false, length = 10)
    private NiveauCriticite niveau;
}
