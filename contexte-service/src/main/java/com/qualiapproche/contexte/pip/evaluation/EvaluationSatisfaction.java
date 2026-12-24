package com.qualiapproche.contexte.pip.evaluation;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "pip_evaluation_satisfaction",
        indexes = {
                @Index(name = "idx_es_pi",        columnList = "partie_interessee_id"),
                @Index(name = "idx_es_revue",      columnList = "revue_id"),
                @Index(name = "idx_es_direction",  columnList = "direction_id")
        })
@Getter
@NoArgsConstructor
@SuperBuilder
public class EvaluationSatisfaction extends AuditEntity {

    @Column(name = "partie_interessee_id", nullable = false)
    private UUID partieInteresseeId;

    @Column(name = "partie_interessee_denomination", length = 200, nullable = false)
    private String partieInteresseeDenomination;

    @Column(name = "revue_id")
    private UUID revueId;

    @Column(name = "date_evaluation", nullable = false)
    private LocalDate dateEvaluation;

    /** Note globale de satisfaction 1..5 */
    @Column(name = "note_satisfaction", nullable = false)
    private int noteSatisfaction;

    @Column(name = "points_positifs", columnDefinition = "TEXT")
    private String pointsPositifs;

    @Column(name = "points_amelioration", columnDefinition = "TEXT")
    private String pointsAmelioration;

    @Column(name = "attentes_non_couvertes", columnDefinition = "TEXT")
    private String attentesNonCouvertes;

    @Column(name = "observations", columnDefinition = "TEXT")
    private String observations;

    /** Entité immuable */
    @PreUpdate
    protected void interdireModification() {
        throw new UnsupportedOperationException("EvaluationSatisfaction est immuable");
    }
}
