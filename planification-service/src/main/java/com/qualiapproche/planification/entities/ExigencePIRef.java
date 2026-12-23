package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "exigence_pi_ref")
public class ExigencePIRef extends AuditEntity {

    @Column(name = "id_externe", nullable = false)
    private String idExterne;

    @Column(name = "partie_interessee_id", nullable = false)
    private UUID partieInteresseeId;

    @Column(name = "libelle", nullable = false)
    private String libelle;

    @Column(name = "satisfaite")
    private Boolean satisfaite;

    @Column(name = "source", nullable = false)
    private String source;

    @Column(name = "synchronise_le", nullable = false)
    private Instant synchroniseLe;

    @Column(name = "obsolete", nullable = false)
    private boolean obsolete;
}
