package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.FrequenceMesure;
import com.qualiapproche.planification.enumeration.OrigineDonnee;
import com.qualiapproche.planification.enumeration.SensPerformance;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Un indicateur de performance, rattaché à un objectif ; il se mesure période par période. */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "indicateur")
public class Indicateur extends AuditEntity {

    /** IND-&lt;sigle du processus&gt;-nn, attribué à la création. */
    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "intitule", nullable = false)
    private String intitule;

    /** Ce que mesure l'indicateur. */
    @Column(name = "definition", nullable = false, columnDefinition = "text")
    private String definition;

    /** La formule, en texte. */
    @Column(name = "mode_calcul", nullable = false, columnDefinition = "text")
    private String modeCalcul;

    @Column(name = "source_donnees")
    private String sourceDonnees;

    @Column(name = "objectif_id", nullable = false)
    private UUID objectifId;

    /** Le processus de l'objectif, recopié pour les lectures par processus. */
    @Column(name = "structure_id", nullable = false)
    private UUID structureId;

    @Column(name = "unite_mesure_id", nullable = false)
    private UUID uniteMesureId;

    @Enumerated(EnumType.STRING)
    @Column(name = "sens", nullable = false, length = 10)
    private SensPerformance sens;

    @Enumerated(EnumType.STRING)
    @Column(name = "frequence", nullable = false, length = 15)
    private FrequenceMesure frequence;

    /** Poids dans l'indice de performance, de 1 à 3. */
    @Column(name = "poids", nullable = false)
    private int poids;

    @Enumerated(EnumType.STRING)
    @Column(name = "origine", nullable = false, length = 15)
    private OrigineDonnee origine;

    @Column(name = "cible", nullable = false, precision = 12, scale = 4)
    private BigDecimal cible;

    /** Au-delà de la cible, dans le mauvais sens : au-delà, « Non atteint ». */
    @Column(name = "seuil_critique", nullable = false, precision = 12, scale = 4)
    private BigDecimal seuilCritique;

    /** Délai de saisie après la fin de période ; vide, celui des réglages. */
    @Column(name = "delai_saisie_jours")
    private Integer delaiSaisieJours;

    @Column(name = "preuve_obligatoire", nullable = false)
    private boolean preuveObligatoire;

    /** Après le pilote, l'autorité de validation de l'indicateur confirme ses résultats (SG, DG…). */
    @Column(name = "double_validation", nullable = false)
    private boolean doubleValidation;

    /** Utilisateur Keycloak qui confirme les résultats, à double validation ; vide sinon. */
    @Column(name = "autorite_validation_id")
    private String autoriteValidationId;

    /** Utilisateur Keycloak qui saisit les résultats de cet indicateur. */
    @Column(name = "responsable_mesure_id", nullable = false)
    private String responsableMesureId;

    @Builder.Default
    @Column(name = "actif", nullable = false)
    private boolean actif = true;

    @Column(name = "date_activation", nullable = false)
    private LocalDate dateActivation;

    @Column(name = "date_desactivation")
    private LocalDate dateDesactivation;

    @Column(name = "motif_desactivation", columnDefinition = "text")
    private String motifDesactivation;

    /** Deux modifications simultanées de l'indicateur ne s'écrasent pas l'une l'autre : la seconde est refusée. */
    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** Ce que le journal compare d'une version à l'autre : cibles, seuils, pondération en tête. */
    public Map<String, Object> releve() {
        Map<String, Object> releve = new LinkedHashMap<>();
        releve.put("intitule", intitule);
        releve.put("definition", definition);
        releve.put("modeCalcul", modeCalcul);
        releve.put("sourceDonnees", sourceDonnees);
        releve.put("objectifId", objectifId);
        releve.put("uniteMesureId", uniteMesureId);
        releve.put("sens", sens);
        releve.put("frequence", frequence);
        releve.put("poids", poids);
        releve.put("origine", origine);
        releve.put("cible", cible == null ? null : cible.stripTrailingZeros().toPlainString());
        releve.put("seuilCritique", seuilCritique == null ? null : seuilCritique.stripTrailingZeros().toPlainString());
        releve.put("delaiSaisieJours", delaiSaisieJours);
        releve.put("preuveObligatoire", preuveObligatoire);
        releve.put("doubleValidation", doubleValidation);
        releve.put("autoriteValidationId", autoriteValidationId);
        releve.put("responsableMesureId", responsableMesureId);
        releve.put("dateActivation", dateActivation);
        return releve;
    }
}
