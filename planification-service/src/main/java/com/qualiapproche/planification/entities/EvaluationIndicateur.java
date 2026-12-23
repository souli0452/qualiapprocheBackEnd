package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.Tendance;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Le calcul d'un indicateur pour une période qui porte un résultat validé : statut, écart, taux,
 * tendance, et les compteurs que lisent les alertes AL-01 et AL-02. Recalculé à chaque validation
 * et à chaque changement de cible, de seuil ou de réglage.
 */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "evaluation_indicateur")
public class EvaluationIndicateur extends AuditEntity {

    @Column(name = "indicateur_id", nullable = false)
    private UUID indicateurId;

    @Column(name = "periode_mesure_id", nullable = false)
    private UUID periodeMesureId;

    @Column(name = "structure_id", nullable = false)
    private UUID structureId;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    /** Code du statut : ATTEINT, VIGILANCE, NON_ATTEINT. */
    @Column(name = "statut", nullable = false, length = 30)
    private String statut;

    @Column(name = "valeur", nullable = false, precision = 12, scale = 4)
    private BigDecimal valeur;

    @Column(name = "ecart", nullable = false, precision = 12, scale = 4)
    private BigDecimal ecart;

    @Column(name = "taux_atteinte", nullable = false, precision = 5, scale = 1)
    private BigDecimal tauxAtteinte;

    /** Vide pour la première valeur validée. */
    @Enumerated(EnumType.STRING)
    @Column(name = "tendance", length = 10)
    private Tendance tendance;

    /** Périodes consécutives au-delà du seuil critique, celle-ci comprise (AL-01). */
    @Column(name = "periodes_sous_seuil", nullable = false)
    private int periodesSousSeuil;

    /** Dégradations consécutives, celle-ci comprise (AL-02). */
    @Column(name = "degradations_consecutives", nullable = false)
    private int degradationsConsecutives;

    @Column(name = "calcule_le", nullable = false)
    private LocalDateTime calculeLe;
}
