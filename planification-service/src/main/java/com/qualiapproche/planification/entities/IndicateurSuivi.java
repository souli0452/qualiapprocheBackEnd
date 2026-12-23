package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.FrequenceSuivi;
import com.qualiapproche.planification.enumeration.NatureIndicateur;
import com.qualiapproche.planification.enumeration.NiveauMesure;
import com.qualiapproche.planification.enumeration.SensSeuil;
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
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "indicateur_suivi")
public class IndicateurSuivi extends AuditEntity {

    private static final BigDecimal CENT = BigDecimal.valueOf(100);

    @Column(name = "risque_id", nullable = false)
    private UUID risqueId;

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", nullable = false, length = 20)
    private NatureIndicateur nature;

    @Column(name = "libelle", nullable = false)
    private String libelle;

    @Column(name = "unite", length = 30)
    private String unite;

    @Column(name = "seuil_alerte", nullable = false, precision = 19, scale = 4)
    private BigDecimal seuilAlerte;

    @Column(name = "seuil_critique", nullable = false, precision = 19, scale = 4)
    private BigDecimal seuilCritique;

    @Enumerated(EnumType.STRING)
    @Column(name = "sens_seuil", nullable = false, length = 20)
    private SensSeuil sensSeuil;

    @Enumerated(EnumType.STRING)
    @Column(name = "frequence", nullable = false, length = 20)
    private FrequenceSuivi frequence;

    @Column(name = "valeur_base", precision = 19, scale = 4)
    private BigDecimal valeurBase;

    @Column(name = "valeur_cible", precision = 19, scale = 4)
    private BigDecimal valeurCible;

    @Column(name = "prochaine_mesure_due", nullable = false)
    private LocalDate prochaineMesureDue;

    @Column(name = "actif", nullable = false)
    private boolean actif = true;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    public NiveauMesure evaluer(BigDecimal valeur) {
        if (sensSeuil == SensSeuil.HAUT_RISQUE) {
            if (valeur.compareTo(seuilCritique) >= 0) {
                return NiveauMesure.CRITIQUE;
            }
            return valeur.compareTo(seuilAlerte) >= 0 ? NiveauMesure.ALERTE : NiveauMesure.NORMAL;
        }
        if (valeur.compareTo(seuilCritique) <= 0) {
            return NiveauMesure.CRITIQUE;
        }
        return valeur.compareTo(seuilAlerte) <= 0 ? NiveauMesure.ALERTE : NiveauMesure.NORMAL;
    }

    public BigDecimal jauge(BigDecimal actuelle) {
        if (actuelle == null || valeurBase == null || valeurCible == null
                || valeurCible.compareTo(valeurBase) == 0) {
            return null;
        }
        BigDecimal valeur = actuelle.subtract(valeurBase)
                .multiply(CENT)
                .divide(valeurCible.subtract(valeurBase), 2, RoundingMode.HALF_UP);
        return valeur.max(BigDecimal.ZERO).min(CENT);
    }
}
