package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.StatutExercice;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;

/**
 * Un exercice de pilotage : l'année de référence des objectifs d'une direction. Un seul par année ;
 * clôturé, il n'accepte plus de saisie et ses résultats sont figés.
 */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "exercice")
public class Exercice extends AuditEntity {

    @Column(name = "annee", nullable = false)
    private int annee;

    @Column(name = "libelle", nullable = false, length = 50)
    private String libelle;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 10)
    private StatutExercice statut;

    /** Une modification et une clôture simultanées de l'exercice ne s'écrasent pas l'une l'autre. */
    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
