package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.PrioriteOpportunite;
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

/** Une cotation datée ; les lignes ne sont jamais remplacées. */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "cotation_opportunite")
public class CotationOpportunite extends AuditEntity {

    @Column(name = "opportunite_id", nullable = false)
    private UUID opportuniteId;

    @Column(name = "attractivite", nullable = false)
    private int attractivite;

    @Column(name = "faisabilite", nullable = false)
    private int faisabilite;

    @Column(name = "score", nullable = false)
    private int score;

    @Enumerated(EnumType.STRING)
    @Column(name = "priorite", nullable = false, length = 20)
    private PrioriteOpportunite priorite;

    @Column(name = "commentaire", columnDefinition = "text")
    private String commentaire;
}
