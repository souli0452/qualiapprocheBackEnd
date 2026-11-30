package com.qualiapproche.planification.pilotage.calcul;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** L'état et le score d'un objectif pour une fenêtre de suivi, photographiés au dernier calcul. */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "evaluation_objectif")
public class EvaluationObjectif extends AuditEntity {

    @Column(name = "objectif_id", nullable = false)
    private UUID objectifId;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    /** Le pire statut parmi ses indicateurs mesurés. */
    @Column(name = "statut", nullable = false, length = 30)
    private String statut;

    @Column(name = "score", precision = 5, scale = 1)
    private BigDecimal score;

    @Column(name = "nb_indicateurs_mesures", nullable = false)
    private int nbIndicateursMesures;

    @Column(name = "mesure_partielle", nullable = false)
    private boolean mesurePartielle;

    @Column(name = "calcule_le", nullable = false)
    private LocalDateTime calculeLe;
}
