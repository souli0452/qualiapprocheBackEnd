package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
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

/**
 * Une version de la cotation pondérée : critères, poids et seuils (RG-ENJ-027).
 *
 * <p>Une version publiée ne se modifie pas : la suivante la remplace, et les évaluations déjà
 * faites restent lisibles avec les règles sous lesquelles elles l'ont été.</p>
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_methode_evaluation")
public class MethodeEvaluation extends AuditEntity {

    @Column(name = "numero", nullable = false)
    private int numero;

    /** À partir de ce score, « pertinent » est proposé. */
    @Column(name = "seuil_pertinent", nullable = false, precision = 5, scale = 2)
    private BigDecimal seuilPertinent;

    /** Entre ce seuil et le précédent, rien n'est tranché : à examiner. */
    @Column(name = "seuil_a_examiner", nullable = false, precision = 5, scale = 2)
    private BigDecimal seuilAExaminer;

    @Column(name = "seuil_priorite_haute", nullable = false, precision = 5, scale = 2)
    private BigDecimal seuilPrioriteHaute;

    @Column(name = "active", nullable = false)
    private boolean active;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "enj_critere", joinColumns = @JoinColumn(name = "methode_id"))
    @OrderColumn(name = "ordre")
    private List<Critere> criteres = new ArrayList<>();
}
