package com.qualiapproche.planification.risque;

import com.qualiapproche.common.base.AuditEntity;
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
 * risque (réponse C15). Le niveau est celui des seuils du jour de la cotation.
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
}
