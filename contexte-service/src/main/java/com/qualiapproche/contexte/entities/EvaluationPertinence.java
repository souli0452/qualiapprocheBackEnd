package com.qualiapproche.contexte.entities;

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

/** Une évaluation de pertinence, gardée telle qu'elle a été rendue. */
@Entity
@Table(name = "pip_evaluation_pertinence",
        indexes = {
                @Index(name = "idx_ep_pi",        columnList = "partie_interessee_id"),
                @Index(name = "idx_ep_direction",  columnList = "direction_id")
        })
@Getter
@NoArgsConstructor
@SuperBuilder
public class EvaluationPertinence extends AuditEntity {

    @Column(name = "partie_interessee_id", nullable = false)
    private UUID partieInteresseeId;

    @Column(name = "partie_interessee_denomination", length = 200, nullable = false)
    private String partieInteresseeDenomination;

    @Column(name = "date_evaluation", nullable = false)
    private LocalDate dateEvaluation;

    /** Score calculé 0..100 */
    @Column(name = "score", nullable = false)
    private int score;

    @Column(name = "pertinente_de_droit", nullable = false)
    private boolean pertinenteDeDroit;

    @Column(name = "note_influence", nullable = false)
    private int noteInfluence;

    @Column(name = "note_interet", nullable = false)
    private int noteInteret;

    @Column(name = "observations", columnDefinition = "TEXT")
    private String observations;

    /** Entité immuable — les mises à jour sont interdites */
    @PreUpdate
    protected void interdireModification() {
        throw new UnsupportedOperationException("EvaluationPertinence est immuable");
    }
}
