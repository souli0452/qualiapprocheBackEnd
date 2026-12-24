package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.StrategieReponse;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Comment l'organisme répond à un enjeu : la stratégie, l'objectif, et ce qui dira qu'il est atteint. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_plan_traitement")
public class PlanTraitement extends AuditEntity {

    @Column(name = "enjeu_id", nullable = false)
    private UUID enjeuId;

    @Enumerated(EnumType.STRING)
    @Column(name = "strategie", nullable = false, length = 15)
    private StrategieReponse strategie;

    @Column(name = "justification_strategie", columnDefinition = "text")
    private String justificationStrategie;

    @Column(name = "objectif", length = 500)
    private String objectif;

    @Column(name = "critere_efficacite", length = 500)
    private String critereEfficacite;

    @Column(name = "valeur_cible", precision = 15, scale = 2)
    private BigDecimal valeurCible;

    @Column(name = "unite", length = 30)
    private String unite;

    @Column(name = "date_evaluation_prevue")
    private LocalDate dateEvaluationPrevue;

    /** Combien de fois le traitement a été relancé, faute d'un plan efficace. */
    @Column(name = "nb_boucles", nullable = false)
    private int nbBoucles;

    /** La boucle où commence le cycle en cours : une revue qui relance un traitement en ouvre un nouveau. */
    @Column(name = "boucle_initiale", nullable = false)
    private int boucleInitiale;

    /** L'évaluation est devant le responsable qualité : elle ne change plus. */
    @Column(name = "evaluation_soumise", nullable = false)
    private boolean evaluationSoumise;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** L'état des champs, pour le journal des modifications. */
    public Map<String, Object> releve() {
        Map<String, Object> releve = new LinkedHashMap<>();
        releve.put("plan.strategie", strategie);
        releve.put("plan.justificationStrategie", justificationStrategie);
        releve.put("plan.objectif", objectif);
        releve.put("plan.critereEfficacite", critereEfficacite);
        releve.put("plan.valeurCible", valeurCible == null ? null : valeurCible.stripTrailingZeros().toPlainString());
        releve.put("plan.unite", unite);
        releve.put("plan.dateEvaluationPrevue", dateEvaluationPrevue);
        return releve;
    }
}
