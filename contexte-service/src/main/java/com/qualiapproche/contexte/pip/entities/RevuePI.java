package com.qualiapproche.contexte.pip.entities;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "pip_revue",
        indexes = {
                @Index(name = "idx_revue_direction",  columnList = "direction_id"),
                @Index(name = "idx_revue_pi",          columnList = "partie_interessee_id"),
                @Index(name = "idx_revue_reference",   columnList = "reference", unique = true)
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class RevuePI extends AuditEntity {

    @Column(name = "reference", length = 20, nullable = false, unique = true)
    private String reference;

    @Column(name = "partie_interessee_id", nullable = false)
    private UUID partieInteresseeId;

    @Column(name = "partie_interessee_denomination", length = 200, nullable = false)
    private String partieInteresseeDenomination;

    @Column(name = "date_revue", nullable = false)
    private LocalDate dateRevue;

    @Column(name = "date_prochaine_revue")
    private LocalDate dateProchainerRevue;

    @Column(name = "objet", length = 300)
    private String objet;

    @Column(name = "contexte", columnDefinition = "TEXT")
    private String contexte;

    @Column(name = "conclusions", columnDefinition = "TEXT")
    private String conclusions;

    @Column(name = "cloturee", nullable = false)
    private boolean cloturee;

    @Column(name = "date_cloture")
    private LocalDate dateCloture;

    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
