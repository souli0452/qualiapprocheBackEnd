package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.NiveauCriticite;
import com.qualiapproche.planification.enumeration.RegleCalcul;
import com.qualiapproche.planification.enumeration.TypeCotation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.util.UUID;

/**
 * Une cotation datée d'un risque. Rien ne s'efface : la suite des cotations est l'historique du
 * risque (réponse C15). Elle garde le paramétrage qui l'a classée — échelles, règle, version — et
 * reste lisible avec son échelle d'origine quand le paramétrage change (UC-01, UC-03).
 */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "cotation_risque")
public class CotationRisque extends AuditEntity {

    @Column(name = "risque_id", nullable = false)
    private UUID risqueId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 10)
    private TypeCotation type;

    @Column(name = "probabilite", nullable = false)
    private int probabilite;

    @Column(name = "gravite", nullable = false)
    private int gravite;

    @Column(name = "score", nullable = false)
    private int score;

    @Enumerated(EnumType.STRING)
    @Column(name = "niveau", nullable = false, length = 10)
    private NiveauCriticite niveau;

    @Column(name = "commentaire", columnDefinition = "text")
    private String commentaire;

    /** Le rang du niveau de maîtrise retenu ; nul pour la cotation brute. */
    @Column(name = "maitrise")
    private Integer maitrise;

    @Column(name = "coefficient_maitrise")
    private Double coefficientMaitrise;

    @Enumerated(EnumType.STRING)
    @Column(name = "regle_calcul", nullable = false, length = 25)
    private RegleCalcul regleCalcul;

    @Column(name = "echelle_probabilite", nullable = false)
    private int echelleProbabilite;

    @Column(name = "echelle_gravite", nullable = false)
    private int echelleGravite;

    /** La version du paramétrage qui a classé la cotation. */
    @Column(name = "version_reglages", nullable = false)
    private long versionReglages;
}
