package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.StatutCampagneRevue;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.UUID;

/** Une campagne de revue ; elle se termine d'elle-même quand toutes ses fiches sont revues. */
@Entity
@Table(name = "pip_campagne_revue",
        indexes = {
                @Index(name = "idx_campagne_revue_annee", columnList = "direction_id,annee,cycle")
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class CampagneRevue extends AuditEntity {

    @Column(name = "reference", length = 20, nullable = false)
    private String reference;

    @Column(name = "annee", nullable = false)
    private int annee;

    @Column(name = "cycle", nullable = false)
    private int cycle;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin")
    private LocalDate dateFin;

    @Column(name = "date_cloture_effective")
    private LocalDate dateClotureEffective;

    @Column(name = "responsable_id", nullable = false)
    private UUID responsableId;

    @Column(name = "parties_ids", columnDefinition = "TEXT")
    private String partiesIds;

    @Column(name = "total_parties", nullable = false)
    private int totalParties;

    @Column(name = "parties_revues", nullable = false)
    private int partiesRevues;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", length = 30, nullable = false)
    private StatutCampagneRevue statut;

    @Column(name = "observations", columnDefinition = "TEXT")
    private String observations;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    public void demarrer() {
        this.statut = StatutCampagneRevue.EN_COURS;
    }

    public void incrementerRevu() {
        this.partiesRevues++;
        if (partiesRevues >= totalParties) {
            this.statut = StatutCampagneRevue.TERMINEE;
        }
    }

    public boolean estComplete() {
        return partiesRevues >= totalParties;
    }
}
