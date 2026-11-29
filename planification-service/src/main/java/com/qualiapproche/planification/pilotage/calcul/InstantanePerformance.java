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

/**
 * La performance d'un processus pour une fenêtre de suivi, photographiée au dernier calcul : l'indice
 * et les compteurs des cartes de synthèse. Garde l'historique de l'indice.
 */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "instantane_performance")
public class InstantanePerformance extends AuditEntity {

    @Column(name = "structure_id", nullable = false)
    private UUID structureId;

    @Column(name = "exercice_id", nullable = false)
    private UUID exerciceId;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    /** Vide si la couverture est sous le minimum : « mesure partielle ». */
    @Column(name = "indice", precision = 5, scale = 1)
    private BigDecimal indice;

    @Column(name = "couverture_pct", nullable = false, precision = 5, scale = 1)
    private BigDecimal couverturePct;

    @Column(name = "nb_objectifs", nullable = false)
    private int nbObjectifs;

    @Column(name = "nb_objectifs_atteints", nullable = false)
    private int nbObjectifsAtteints;

    @Column(name = "nb_indicateurs", nullable = false)
    private int nbIndicateurs;

    @Column(name = "nb_indicateurs_atteints", nullable = false)
    private int nbIndicateursAtteints;

    @Column(name = "nb_mesures_en_retard", nullable = false)
    private int nbMesuresEnRetard;

    @Column(name = "calcule_le", nullable = false)
    private LocalDateTime calculeLe;
}
