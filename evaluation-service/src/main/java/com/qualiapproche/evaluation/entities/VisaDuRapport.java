package com.qualiapproche.evaluation.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Une décision prise sur le rapport : à quelle étape, par qui, quand. Les visas forment le cartouche. */
@Getter
@Setter
@Builder
@Embeddable
@NoArgsConstructor
@AllArgsConstructor
public class VisaDuRapport {

    @Column(name = "etape", nullable = false)
    private String etape;

    /** Faux pour un renvoi. */
    @Column(name = "favorable", nullable = false)
    private boolean favorable;

    @Column(name = "auteur_id")
    private String auteurId;

    @Column(name = "auteur_nom")
    private String auteurNom;

    @Column(name = "commentaire", columnDefinition = "TEXT")
    private String commentaire;

    @Column(name = "vise_le", nullable = false)
    private LocalDateTime viseLe;
}
