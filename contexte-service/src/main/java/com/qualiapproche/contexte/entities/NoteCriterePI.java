package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.UUID;

/** La note d'un critère dans une évaluation, avec le poids qu'il avait alors. */
@Entity
@Table(name = "pip_note_critere",
        indexes = {
                @Index(name = "idx_nc_eval", columnList = "evaluation_pertinence_id"),
                @Index(name = "idx_nc_direction", columnList = "direction_id")
        })
@Getter
@NoArgsConstructor
@SuperBuilder
public class NoteCriterePI extends AuditEntity {

    @Column(name = "evaluation_pertinence_id", nullable = false)
    private UUID evaluationPertinenceId;

    @Column(name = "critere_id", nullable = false)
    private UUID critereId;

    @Column(name = "critere_code", length = 10, nullable = false)
    private String critereCode;

    @Column(name = "critere_libelle", length = 200, nullable = false)
    private String critereLibelle;

    /** Poids au moment de l'évaluation (snapshot) */
    @Column(name = "poids", nullable = false)
    private int poids;

    /** Note de 1 à 4 */
    @Column(name = "note", nullable = false)
    private int note;

    @Column(name = "commentaire", length = 500)
    private String commentaire;
}
