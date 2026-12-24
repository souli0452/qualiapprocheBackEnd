package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/** Une synthèse figée pour la revue de direction. Aucun point d'entrée ne la modifie ni ne l'efface (RG-ENJ-101). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_synthese_rd")
public class Synthese extends AuditEntity {

    @Column(name = "reference", nullable = false, updatable = false, length = 20)
    private String reference;

    @Column(name = "periode_debut", nullable = false, updatable = false)
    private LocalDate periodeDebut;

    @Column(name = "periode_fin", nullable = false, updatable = false)
    private LocalDate periodeFin;

    @Column(name = "commentaire", updatable = false, columnDefinition = "text")
    private String commentaire;

    /** {@code ContenuSynthese} en JSON. */
    @Column(name = "contenu", nullable = false, updatable = false, columnDefinition = "text")
    private String contenu;
}
