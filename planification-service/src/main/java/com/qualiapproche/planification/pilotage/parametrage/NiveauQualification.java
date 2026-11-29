package com.qualiapproche.planification.pilotage.parametrage;

import com.qualiapproche.common.parametrage.ParametreBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/** Un statut d'indicateur ou d'objectif (Atteint, Vigilance, Non atteint, Non renseigné) et ce qu'il vaut dans l'indice. */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "niveau_qualification")
public class NiveauQualification extends ParametreBase {

    /** Couleur de la pastille, #RRGGBB. */
    @Column(name = "couleur", length = 7, nullable = false)
    private String couleur;

    /** Points retenus dans l'indice de performance (0 à 100). */
    @Column(name = "points", nullable = false)
    private int points;

    /** Faux : l'indicateur est exclu de l'indice (Non renseigné). */
    @Column(name = "inclus_dans_indice", nullable = false)
    private boolean inclusDansIndice;

    /** Du meilleur au pire : l'état d'un objectif est le pire statut de ses indicateurs. */
    @Column(name = "rang_gravite", nullable = false)
    private int rangGravite;
}
