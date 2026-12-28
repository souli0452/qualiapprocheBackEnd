package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.DecisionRevue;
import com.qualiapproche.contexte.enumeration.DeclencheurRevue;
import com.qualiapproche.contexte.enumeration.Pertinence;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Le réexamen d'une partie intéressée, avec la situation avant et après. */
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

    @Enumerated(EnumType.STRING)
    @Column(name = "declencheur", length = 30)
    private DeclencheurRevue declencheur;

    @Column(name = "score_precedent", precision = 5, scale = 2)
    private BigDecimal scorePrecedent;

    @Enumerated(EnumType.STRING)
    @Column(name = "pertinence_precedente", length = 20)
    private Pertinence pertinencePrecedente;

    @Column(name = "conclusions", columnDefinition = "TEXT")
    private String conclusions;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", length = 20)
    private DecisionRevue decision;

    @Column(name = "score_nouveau", precision = 5, scale = 2)
    private BigDecimal scoreNouveau;

    @Enumerated(EnumType.STRING)
    @Column(name = "pertinence_nouvelle", length = 20)
    private Pertinence pertinenceNouvelle;

    @Column(name = "cloturee", nullable = false)
    private boolean cloturee;

    @Column(name = "date_cloture")
    private LocalDate dateCloture;

    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
