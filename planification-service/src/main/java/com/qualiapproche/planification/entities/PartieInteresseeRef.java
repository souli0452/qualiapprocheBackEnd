package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.ImportanceContexte;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "partie_interessee_ref")
public class PartieInteresseeRef extends AuditEntity {

    @Column(name = "id_externe", nullable = false)
    private String idExterne;

    @Column(name = "libelle", nullable = false)
    private String libelle;

    @Enumerated(EnumType.STRING)
    @Column(name = "influence", nullable = false, length = 20)
    private ImportanceContexte influence;

    @Column(name = "source", nullable = false)
    private String source;

    @Column(name = "synchronise_le", nullable = false)
    private Instant synchroniseLe;

    @Column(name = "obsolete", nullable = false)
    private boolean obsolete;
}
