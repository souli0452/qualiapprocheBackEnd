package com.qualiapproche.contexte.pip.parametrage;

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

import java.util.UUID;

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

    /** Une configuration par direction — direction_id est déjà dans AuditEntity */

    /** Seuil de score pour considérer une PI comme pertinente (défaut 50) */
    @Column(name = "seuil_pertinence", nullable = false)
    private int seuilPertinence;

    /** Délai en mois entre deux revues obligatoires (défaut 12) */
    @Column(name = "periodicite_revue_mois", nullable = false)
    private int periodiciteRevueMois;

    /** Délai en jours avant échéance pour déclencher une relance (défaut 30) */
    @Column(name = "delai_relance_jours", nullable = false)
    private int delaiRelanceJours;

    /** Responsable global du PIP */
    @Column(name = "responsable_pip_id")
    private UUID responsablePipId;

    @Column(name = "responsable_pip_nom", length = 200)
    private String responsablePipNom;

    @Column(name = "activations_conflit", nullable = false)
    private boolean activationsConflit;

    @Column(name = "observations", columnDefinition = "TEXT")
    private String observations;

    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
