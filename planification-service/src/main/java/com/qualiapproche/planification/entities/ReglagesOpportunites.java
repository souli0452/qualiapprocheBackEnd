package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Les critères des opportunités (écran « Critères des opportunités » de la maquette) : les
 * libellés de niveau des trois échelles — Potentiel, Faisabilité, Intérêt stratégique — et les
 * seuils de priorité (score = potentiel × faisabilité). Une ligne par direction ; les valeurs
 * livrées reprennent les défauts de la maquette.
 */
@Getter
@Setter
@Entity
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "reglages_opportunites")
public class ReglagesOpportunites extends AuditEntity {

    @Builder.Default
    @ElementCollection
    @CollectionTable(name = "opp_echelle_potentiel", joinColumns = @JoinColumn(name = "reglages_id"))
    @OrderColumn(name = "rang")
    @Column(name = "libelle", nullable = false, length = 100)
    private List<String> echellePotentiel = new ArrayList<>(
            List.of("Très faible", "Faible", "Moyen", "Élevé", "Très élevé"));

    @Builder.Default
    @ElementCollection
    @CollectionTable(name = "opp_echelle_faisabilite", joinColumns = @JoinColumn(name = "reglages_id"))
    @OrderColumn(name = "rang")
    @Column(name = "libelle", nullable = false, length = 100)
    private List<String> echelleFaisabilite = new ArrayList<>(
            List.of("Très difficile", "Difficile", "Moyenne", "Facile", "Très facile"));

    @Builder.Default
    @ElementCollection
    @CollectionTable(name = "opp_echelle_interet", joinColumns = @JoinColumn(name = "reglages_id"))
    @OrderColumn(name = "rang")
    @Column(name = "libelle", nullable = false, length = 100)
    private List<String> echelleInteret = new ArrayList<>(List.of("Faible", "Moyen", "Fort"));

    /** Score à partir duquel une opportunité est « À étudier ». */
    @Builder.Default
    @Column(name = "seuil_a_etudier", nullable = false)
    private int seuilAEtudier = 8;

    /** Score à partir duquel une opportunité est « Prioritaire ». */
    @Builder.Default
    @Column(name = "seuil_prioritaire", nullable = false)
    private int seuilPrioritaire = 15;
}
