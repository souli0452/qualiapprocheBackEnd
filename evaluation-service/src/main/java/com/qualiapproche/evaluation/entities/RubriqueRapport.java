package com.qualiapproche.evaluation.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Une rubrique que l'équipe ajoute au rapport — « Points faibles globaux » —, sous le titre de son choix. */
@Getter
@Setter
@Embeddable
@EqualsAndHashCode
@NoArgsConstructor
@AllArgsConstructor
public class RubriqueRapport {

    @Column(name = "titre", nullable = false)
    private String titre;

    @Column(name = "contenu", columnDefinition = "TEXT")
    private String contenu;
}
