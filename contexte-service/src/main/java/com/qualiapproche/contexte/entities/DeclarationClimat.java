package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.StatutClimat;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Ce que l'organisme déclare du changement climatique (ISO 9001 §4.1). Une seule est en vigueur ; une
 * nouvelle se prépare à côté, et la remplace une fois validée par la direction (RG-ENJ-080).
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_evaluation_climat")
public class DeclarationClimat extends AuditEntity {

    @Column(name = "reference", nullable = false, length = 20)
    private String reference;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 10)
    private StatutClimat statut;

    /** {@code null} tant que rien n'est déterminé : aucun réglage ne le rend pertinent par défaut (RG-ENJ-083). */
    @Enumerated(EnumType.STRING)
    @Column(name = "decision", length = 15)
    private NiveauPertinence decision;

    @Column(name = "justification", columnDefinition = "text")
    private String justification;

    @Column(name = "consequences", columnDefinition = "text")
    private String consequences;

    @Column(name = "surveillance", columnDefinition = "text")
    private String surveillance;

    @Column(name = "date_reexamen")
    private LocalDate dateReexamen;

    @Column(name = "date_decision")
    private LocalDate dateDecision;

    @Column(name = "valideur_id")
    private String valideurId;

    @Column(name = "valideur_nom")
    private String valideurNom;

    @Column(name = "motif_retour", columnDefinition = "text")
    private String motifRetour;

    /** Dernier rappel du réexamen, et dernière alerte d'une déclaration sans enjeu lié : l'un et l'autre s'espacent. */
    @Column(name = "rappel_reexamen")
    private LocalDate rappelReexamen;

    @Column(name = "alerte_coherence")
    private LocalDate alerteCoherence;

    @BatchSize(size = 50)
    @ElementCollection
    @CollectionTable(name = "enj_climat_axe", joinColumns = @JoinColumn(name = "climat_id"))
    private Set<AxeExamine> axes = new LinkedHashSet<>();

    @BatchSize(size = 50)
    @ElementCollection
    @CollectionTable(name = "enj_climat_lien", joinColumns = @JoinColumn(name = "climat_id"))
    private Set<LienClimat> liens = new LinkedHashSet<>();

    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
