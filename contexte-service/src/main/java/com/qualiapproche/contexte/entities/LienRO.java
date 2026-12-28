package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.util.UUID;

/** Le lien d'une partie intéressée vers un risque ou une opportunité, que tient le module Risques. */
@Entity
@Table(name = "pip_lien_ro",
        uniqueConstraints = @UniqueConstraint(columnNames = {"direction_id", "partie_interessee_id", "risque_opportunite_id"}),
        indexes = {
                @Index(name = "idx_lien_ro_pi", columnList = "direction_id,partie_interessee_id"),
                @Index(name = "idx_lien_ro_ro", columnList = "direction_id,risque_opportunite_id")
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class LienRO extends AuditEntity {

    @Column(name = "partie_interessee_id", nullable = false)
    private UUID partieInteresseeId;

    @Column(name = "risque_opportunite_id", nullable = false)
    private UUID risqueOpportuniteId;

    @Column(name = "type_ro", length = 15)
    private String typeRO;

    @Column(name = "description_lien", length = 500)
    private String descriptionLien;

    @Column(name = "actif", nullable = false)
    private boolean actif = true;
}
