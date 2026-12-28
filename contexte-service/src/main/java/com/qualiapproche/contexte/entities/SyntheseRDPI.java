package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** L'état du registre figé pour la revue de direction ; une synthèse par année et par cycle. */
@Entity
@Table(name = "pip_synthese_rdp",
        uniqueConstraints = @UniqueConstraint(columnNames = {"direction_id", "annee", "cycle"}),
        indexes = {
                @Index(name = "idx_synthese_rdp_direction", columnList = "direction_id,annee,cycle")
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class SyntheseRDPI extends AuditEntity {

    @Column(name = "annee", nullable = false)
    private int annee;

    @Column(name = "cycle", nullable = false)
    private int cycle;

    @Column(name = "date_rdpi", nullable = false)
    private LocalDate dateRDPI;

    @Column(name = "redacteur_id")
    private UUID redacteurId;

    @Column(name = "total_parties_actives", nullable = false)
    private int totalPartiesActives;

    @Column(name = "total_pertinentes", nullable = false)
    private int totalPertinentes;

    @Column(name = "total_a_examiner", nullable = false)
    private int totalAExaminer;

    @Column(name = "total_non_pertinentes", nullable = false)
    private int totalNonPertinentes;

    @Column(name = "total_exigences_retenues", nullable = false)
    private int totalExigencesRetenues;

    @Column(name = "total_exigences_traitees", nullable = false)
    private int totalExigencesTraitees;

    @Column(name = "exigences_en_retard", nullable = false)
    private int exigencesEnRetard;

    @Column(name = "releves_periode", nullable = false)
    private int relevesPeriode;

    @Column(name = "points_positifs", length = 2000)
    private String pointsPositifs;

    @Column(name = "points_vigilance", length = 2000)
    private String pointsVigilance;

    @Column(name = "decisions", length = 2000)
    private String decisions;

    @Column(name = "prochain_revue_objectifs", length = 1000)
    private String prochainRevueObjectifs;

    @Column(name = "prochaine_revue_prevue")
    private LocalDate prochaineRevuePrevue;

    @Column(name = "valide", nullable = false)
    private boolean valide = false;

    @Column(name = "valide_le")
    private LocalDateTime valideLe;

    @Column(name = "valide_par_id")
    private UUID valideParId;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    public void valider(UUID valideurId) {
        this.valide = true;
        this.valideLe = LocalDateTime.now();
        this.valideParId = valideurId;
    }
}
