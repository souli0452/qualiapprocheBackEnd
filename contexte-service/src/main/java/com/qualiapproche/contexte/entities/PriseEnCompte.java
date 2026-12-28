package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.DecisionTraitement;
import com.qualiapproche.contexte.enumeration.ModePriseEnCompte;
import com.qualiapproche.contexte.enumeration.MotifNonTraitement;
import com.qualiapproche.contexte.enumeration.NiveauSatisfaction;
import com.qualiapproche.contexte.enumeration.StatutPriseEnCompte;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.UUID;

/** Ce que l'organisme décide pour une exigence, et ce qu'il en a réalisé. */
@Entity
@Table(name = "pip_prise_en_compte",
        uniqueConstraints = @UniqueConstraint(columnNames = {"direction_id", "exigence_id"}),
        indexes = {
                @Index(name = "idx_prise_en_compte_pi", columnList = "direction_id,partie_interessee_id")
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class PriseEnCompte extends AuditEntity {

    @Column(name = "exigence_id", nullable = false)
    private UUID exigenceId;

    @Column(name = "exigence_libelle", length = 300)
    private String exigenceLibelle;

    @Column(name = "partie_interessee_id", nullable = false)
    private UUID partieInteresseeId;

    @Column(name = "processus_porteur_id", length = 100)
    private String processusPorteurId;

    @Column(name = "processus_porteur_libelle", length = 200)
    private String processusPorteurLibelle;

    @Column(name = "responsable_id")
    private UUID responsableId;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision_traitement", length = 50, nullable = false)
    private DecisionTraitement decisionTraitement;

    @Enumerated(EnumType.STRING)
    @Column(name = "motif_non_traitement", length = 50)
    private MotifNonTraitement motifNonTraitement;

    @Column(name = "motif_non_traitement_texte", columnDefinition = "TEXT")
    private String motifNonTraitementTexte;

    @Column(name = "date_engagement")
    private LocalDate dateEngagement;

    @Column(name = "date_realisation")
    private LocalDate dateRealisation;

    @Enumerated(EnumType.STRING)
    @Column(name = "satisfaction", length = 50)
    private NiveauSatisfaction satisfaction;

    @Column(name = "methode_mesure", length = 300)
    private String methodeMesure;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode_prise_en_compte", length = 50)
    private ModePriseEnCompte modePriseEnCompte;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", length = 30, nullable = false)
    private StatutPriseEnCompte statut;

    @Column(name = "observations", columnDefinition = "TEXT")
    private String observations;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    public boolean peutEtreModifiee() {
        return statut != StatutPriseEnCompte.REALISEE && statut != StatutPriseEnCompte.ANNULEE;
    }

    public void realiser(LocalDate dateRealisation, NiveauSatisfaction sat) {
        this.dateRealisation = dateRealisation;
        this.satisfaction = sat;
        this.statut = StatutPriseEnCompte.REALISEE;
    }
}
