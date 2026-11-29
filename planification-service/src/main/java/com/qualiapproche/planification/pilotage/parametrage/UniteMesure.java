package com.qualiapproche.planification.pilotage.parametrage;

import com.qualiapproche.common.parametrage.ParametreBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/** Une unité de mesure d'indicateur (%, h…) : son symbole, sa précision et les bornes de la saisie. */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "unite_mesure")
public class UniteMesure extends ParametreBase {

    /** Symbole affiché après la valeur. */
    @Column(name = "symbole", length = 10, nullable = false)
    private String symbole;

    /** Décimales à la saisie et à l'affichage. */
    @Column(name = "nb_decimales", nullable = false)
    private int nbDecimales;

    /** Borne basse de la saisie ; vide, aucune. */
    @Column(name = "valeur_min", precision = 12, scale = 4)
    private BigDecimal valeurMin;

    /** Borne haute de la saisie ; vide, aucune. */
    @Column(name = "valeur_max", precision = 12, scale = 4)
    private BigDecimal valeurMax;
}
