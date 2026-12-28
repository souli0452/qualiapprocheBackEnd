package com.qualiapproche.evaluation.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.evaluation.enumeration.NatureDeModification;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Ce qu'une demande change à un audit. Une valeur absente veut dire « inchangée ». */
@Getter
@Setter
@Entity
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "ligne_modification_programme")
public class LigneDeModification extends AuditEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "demande_id", nullable = false)
    private DemandeDeModification demande;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "audit_id", nullable = false)
    private Audit audit;

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", nullable = false, length = 20)
    private NatureDeModification nature;

    @Column(name = "date_debut_prevue")
    private LocalDate dateDebutPrevue;

    @Column(name = "date_fin_prevue")
    private LocalDate dateFinPrevue;

    @Column(name = "processus_id")
    private UUID processusId;

    @Column(name = "responsable_equipe_id")
    private UUID responsableEquipeId;

    /** Distingue « équipe inchangée » de « plus aucun auditeur associé » : les deux donnent une liste vide. */
    @Column(name = "membres_modifies", nullable = false)
    private boolean membresModifies;

    @Convert(converter = IdentifiantsEnTexte.class)
    @Column(name = "membre_equipe_ids", columnDefinition = "TEXT")
    private List<String> membreEquipeIds;

    /** Pourquoi la ligne n'a pas pu s'appliquer à l'approbation — l'audit avait démarré entre-temps... */
    @Column(name = "non_appliquee", columnDefinition = "TEXT")
    private String nonAppliquee;
}
