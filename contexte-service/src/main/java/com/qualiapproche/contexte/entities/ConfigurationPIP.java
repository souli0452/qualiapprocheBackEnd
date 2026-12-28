package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Les réglages du module pour une direction ; une seule ligne par direction. */
@Entity
@Table(name = "pip_configuration",
        indexes = {
                @Index(name = "idx_pipconf_direction", columnList = "direction_id", unique = true)
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class ConfigurationPIP extends AuditEntity {

    /** Seuil score (%) pour PERTINENTE (défaut 60) */
    @Column(name = "seuil_pertinente", nullable = false)
    private int seuilPertinente;

    /** Seuil score (%) pour A_REEXAMINER (défaut 40) */
    @Column(name = "seuil_a_reexaminer", nullable = false)
    private int seuilAReexaminer;

    /** Fréquence de revue en mois pour PI PERTINENTE à haute surveillance (défaut 6) */
    @Column(name = "freq_haute_mois", nullable = false)
    private int freqHauteMois;

    /** Fréquence de revue en mois pour PI PERTINENTE standard (défaut 12) */
    @Column(name = "freq_standard_mois", nullable = false)
    private int freqStandardMois;

    /** Fréquence de revue en mois pour PI NON_PERTINENTE (défaut 24) */
    @Column(name = "freq_non_pertinente_mois", nullable = false)
    private int freqNonPertinenteMois;

    /** Délai en jours avant échéance pour déclencher une relance (défaut 30) */
    @Column(name = "delai_relance_jours", nullable = false)
    private int delaiRelanceJours;

    /** Responsable global du PIP */
    @Column(name = "responsable_pip_id")
    private UUID responsablePipId;

    @Column(name = "responsable_pip_nom", length = 200)
    private String responsablePipNom;

    /** Activation du circuit de gestion des conflits */
    @Column(name = "activations_conflit", nullable = false)
    private boolean activationsConflit;

    /** Seuil budgétaire en centimes déclenchant un arbitrage direction (défaut 5 000 000) */
    @Column(name = "seuil_budget")
    private Long seuilBudget;

    @Column(name = "observations", columnDefinition = "TEXT")
    private String observations;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** Ce que le journal compare d'un réglage à l'autre. */
    public Map<String, Object> releve() {
        Map<String, Object> releve = new LinkedHashMap<>();
        releve.put("seuilPertinente", seuilPertinente);
        releve.put("seuilAReexaminer", seuilAReexaminer);
        releve.put("freqHauteMois", freqHauteMois);
        releve.put("freqStandardMois", freqStandardMois);
        releve.put("freqNonPertinenteMois", freqNonPertinenteMois);
        releve.put("delaiRelanceJours", delaiRelanceJours);
        releve.put("responsablePip", responsablePipNom);
        releve.put("activationsConflit", activationsConflit);
        releve.put("seuilBudget", seuilBudget);
        releve.put("observations", observations);
        return releve;
    }
}
