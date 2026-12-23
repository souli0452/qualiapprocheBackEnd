package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.ResultatEfficacite;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Une évaluation de l'efficacité du plan ; elle ne se modifie pas, la suivante la remplace. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_evaluation_efficacite")
public class EvaluationEfficacite extends AuditEntity {

    @Column(name = "enjeu_id", nullable = false)
    private UUID enjeuId;

    @Column(name = "boucle", nullable = false)
    private int boucle;

    @Enumerated(EnumType.STRING)
    @Column(name = "resultat", nullable = false, length = 25)
    private ResultatEfficacite resultat;

    @Column(name = "valeur_mesuree", nullable = false, length = 100)
    private String valeurMesuree;

    @Column(name = "constat", nullable = false, columnDefinition = "text")
    private String constat;
}
