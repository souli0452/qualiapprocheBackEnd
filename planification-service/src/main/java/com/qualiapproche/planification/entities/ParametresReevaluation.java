package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Les paramètres de suivi et réévaluation (écran « Réévaluation & notifications » de la
 * maquette) : la période d'observation avant réévaluation et le seuil d'alerte sur les
 * réévaluations répétées sans succès. Une ligne par direction.
 */
@Getter
@Setter
@Entity
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "parametres_reevaluation")
public class ParametresReevaluation extends AuditEntity {

    /** Jours d'observation avant d'exiger une réévaluation. */
    @Builder.Default
    @Column(name = "periode_observation_jours", nullable = false)
    private int periodeObservationJours = 30;

    /** Nombre de réévaluations sans succès à partir duquel une alerte part. */
    @Builder.Default
    @Column(name = "seuil_reevaluations_sans_succes", nullable = false)
    private int seuilReevaluationsSansSucces = 2;
}
