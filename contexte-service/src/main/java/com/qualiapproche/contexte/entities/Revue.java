package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.DecisionDeRevue;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.TypeRevue;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

/** Une revue d'enjeu : ce qu'il valait à l'ouverture, ce qu'on a constaté, ce qu'on en décide. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_revue")
public class Revue extends AuditEntity {

    @Column(name = "enjeu_id", nullable = false, updatable = false)
    private UUID enjeuId;

    @Column(name = "reference", nullable = false, length = 20)
    private String reference;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private TypeRevue type;

    @Column(name = "motif_ouverture", nullable = false, columnDefinition = "text")
    private String motifOuverture;

    @Column(name = "date_ouverture", nullable = false)
    private LocalDate dateOuverture;

    /** Ce que la revue remet en cause ; c'est aussi ce que les autres modules lisent tant qu'elle n'est pas validée. */
    @Enumerated(EnumType.STRING)
    @Column(name = "pertinence_avant", length = 15)
    private NiveauPertinence pertinenceAvant;

    @Enumerated(EnumType.STRING)
    @Column(name = "priorite_avant", length = 10)
    private Priorite prioriteAvant;

    /** L'évaluation faite pendant la revue ; sans elle, la revue ne se soumet pas. */
    @Column(name = "evaluation_id")
    private UUID evaluationId;

    @Column(name = "evolution", columnDefinition = "text")
    private String evolution;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", length = 15)
    private DecisionDeRevue decision;

    @Column(name = "motif_decision", columnDefinition = "text")
    private String motifDecision;

    /** {@code null} tant que la revue n'est pas validée. */
    @Column(name = "date_cloture")
    private LocalDate dateCloture;

    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
