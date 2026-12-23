package com.qualiapproche.planification.entities;

import com.qualiapproche.planification.enumeration.AxeEchelle;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Le libellé et la définition d'un niveau d'un axe (US-02) : « 4 — Probable : plusieurs fois par an ». */
@Getter
@Embeddable
@NoArgsConstructor
@AllArgsConstructor
public class NiveauEchelle {

    @Enumerated(EnumType.STRING)
    @Column(name = "axe", nullable = false, length = 15)
    private AxeEchelle axe;

    @Column(name = "rang", nullable = false)
    private int rang;

    @Column(name = "libelle", nullable = false, length = 100)
    private String libelle;

    @Column(name = "description", length = 500)
    private String description;
}
