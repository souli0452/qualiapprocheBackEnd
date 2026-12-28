package com.qualiapproche.evaluation.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.evaluation.enumeration.StatutDemande;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Une demande de modification d'un programme approuvé (rapport d'observations, point 3).
 *
 * <p>Elle ne porte que des propositions : les audits gardent leurs dates et leur équipe validées
 * tant qu'elle n'est pas approuvée. Refusée, elle n'a rien changé.</p>
 */
@Getter
@Setter
@Entity
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "demande_modification_programme")
public class DemandeDeModification extends AuditEntity {

    @Version
    @Column(name = "verrou_version", nullable = false)
    private long verrouVersion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "programme_id", nullable = false)
    private ProgrammeAudit programme;

    @Column(name = "motif", nullable = false, columnDefinition = "TEXT")
    private String motif;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 20)
    private StatutDemande statut = StatutDemande.EN_APPROBATION;

    /** Ce que l'approbateur a écrit en décidant. */
    @Column(name = "observation", columnDefinition = "TEXT")
    private String observation;

    @Column(name = "decidee_le")
    private LocalDateTime decideeLe;

    @Column(name = "decidee_par")
    private String decideePar;

    @Builder.Default
    @OneToMany(mappedBy = "demande", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LigneDeModification> lignes = new ArrayList<>();

    public void decider(boolean approuvee, String par, String commentaire) {
        statut = approuvee ? StatutDemande.APPROUVEE : StatutDemande.REFUSEE;
        observation = commentaire;
        decideePar = par;
        decideeLe = LocalDateTime.now();
    }
}
