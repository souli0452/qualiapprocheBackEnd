package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.ImportanceContexte;
import com.qualiapproche.planification.enumeration.OrientationEnjeu;
import com.qualiapproche.planification.enumeration.TypeEnjeu;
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
@Table(name = "enjeu_ref")
public class EnjeuRef extends AuditEntity {

    @Column(name = "id_externe", nullable = false)
    private String idExterne;

    @Column(name = "libelle", nullable = false)
    private String libelle;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private TypeEnjeu type;

    @Enumerated(EnumType.STRING)
    @Column(name = "orientation", length = 20)
    private OrientationEnjeu orientation;

    @Enumerated(EnumType.STRING)
    @Column(name = "importance", nullable = false, length = 20)
    private ImportanceContexte importance;

    @Column(name = "source", nullable = false)
    private String source;

    @Column(name = "synchronise_le", nullable = false)
    private Instant synchroniseLe;

    @Column(name = "obsolete", nullable = false)
    private boolean obsolete;
}
