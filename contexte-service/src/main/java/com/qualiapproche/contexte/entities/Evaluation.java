package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.ResultatPropose;
import com.qualiapproche.contexte.enumeration.TypeMethode;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Une évaluation de pertinence. Jamais modifiée : la suivante s'ajoute (RG-ENJ-024). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_evaluation")
public class Evaluation extends AuditEntity {

    @Column(name = "enjeu_id", nullable = false, updatable = false)
    private UUID enjeuId;

    /** La revue pendant laquelle elle a été faite ; {@code null} pour l'évaluation initiale. */
    @Column(name = "revue_id", updatable = false)
    private UUID revueId;

    @Enumerated(EnumType.STRING)
    @Column(name = "methode", nullable = false, length = 20)
    private TypeMethode methode;

    /** La version de la cotation appliquée ; {@code null} pour une évaluation qualitative. */
    @Column(name = "version_methode")
    private Integer versionMethode;

    @Column(name = "score", precision = 5, scale = 2)
    private BigDecimal score;

    @Enumerated(EnumType.STRING)
    @Column(name = "resultat_propose", length = 15)
    private ResultatPropose resultatPropose;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", nullable = false, length = 15)
    private NiveauPertinence decision;

    @Column(name = "justification", nullable = false, columnDefinition = "text")
    private String justification;

    /** Pourquoi la décision contredit le résultat proposé (RG-ENJ-023). */
    @Column(name = "motif_ecart", columnDefinition = "text")
    private String motifEcart;

    @Enumerated(EnumType.STRING)
    @Column(name = "priorite_proposee", length = 10)
    private Priorite prioriteProposee;

    @Enumerated(EnumType.STRING)
    @Column(name = "priorite", length = 10)
    private Priorite priorite;

    @Column(name = "motif_priorite", columnDefinition = "text")
    private String motifPriorite;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "enj_note_critere", joinColumns = @JoinColumn(name = "evaluation_id"))
    @OrderColumn(name = "ordre")
    private List<NoteCritere> notes = new ArrayList<>();
}
