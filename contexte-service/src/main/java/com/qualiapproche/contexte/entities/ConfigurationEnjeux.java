package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.TypeMethode;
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

/** Les réglages du module, propres à une direction. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_configuration")
public class ConfigurationEnjeux extends AuditEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "methode_defaut", nullable = false, length = 20)
    private TypeMethode methodeDefaut;

    /** Mois entre deux revues d'un enjeu, selon sa priorité (RG-ENJ-050). */
    @Column(name = "frequence_haute", nullable = false)
    private int frequenceHaute;

    @Column(name = "frequence_moyenne", nullable = false)
    private int frequenceMoyenne;

    @Column(name = "frequence_basse", nullable = false)
    private int frequenceBasse;

    /** Un enjeu écarté se réexamine aussi : la non-pertinence est une décision, qui vieillit. */
    @Column(name = "frequence_non_pertinent", nullable = false)
    private int frequenceNonPertinent;

    /** Les cas soumis à la direction (RG-ENJ-046). */
    @Column(name = "arbitrage_haute", nullable = false)
    private boolean arbitrageHaute;

    @Column(name = "arbitrage_confidentiel", nullable = false)
    private boolean arbitrageConfidentiel;

    @Column(name = "arbitrage_climat", nullable = false)
    private boolean arbitrageClimat;

    /** Au-delà de ce budget, le plan d'actions passe devant la direction (RG-ENJ-162) ; en FCFA. */
    @Column(name = "seuil_budget_arbitrage", nullable = false, precision = 15, scale = 2)
    private BigDecimal seuilBudgetArbitrage;

    /** À chacun, chaque matin, ce qui l'attend ; en plus des courriels de chaque événement. */
    @Column(name = "recapitulatif_quotidien", nullable = false)
    private boolean recapitulatifQuotidien;

    @Column(name = "dernier_recapitulatif")
    private LocalDate dernierRecapitulatif;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** La fréquence de revue que commande une priorité ; sans priorité, celle d'un enjeu non pertinent. */
    public int frequence(Priorite priorite) {
        if (priorite == null) {
            return frequenceNonPertinent;
        }
        return switch (priorite) {
            case HAUTE -> frequenceHaute;
            case MOYENNE -> frequenceMoyenne;
            case BASSE -> frequenceBasse;
        };
    }
}
