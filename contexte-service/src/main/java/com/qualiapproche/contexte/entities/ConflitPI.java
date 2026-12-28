package com.qualiapproche.contexte.entities;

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

/** Un conflit avec une partie intéressée, tranché par la direction quand il le requiert. */
@Entity
@Table(name = "pip_conflit",
        indexes = {
                @Index(name = "idx_conf_direction", columnList = "direction_id"),
                @Index(name = "idx_conf_pi",         columnList = "partie_interessee_id"),
                @Index(name = "idx_conf_reference",  columnList = "reference", unique = true)
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class ConflitPI extends AuditEntity {

    @Column(name = "reference", length = 20, nullable = false, unique = true)
    private String reference;

    @Column(name = "partie_interessee_id", nullable = false)
    private UUID partieInteresseeId;

    @Column(name = "partie_interessee_denomination", length = 200, nullable = false)
    private String partieInteresseeDenomination;

    @Column(name = "objet", length = 300, nullable = false)
    private String objet;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "date_signalement", nullable = false)
    private LocalDate dateSignalement;

    @Column(name = "arbitrage_direction_requis", nullable = false)
    private boolean arbitrageDirectionRequis;

    @Column(name = "decision_arbitrage", columnDefinition = "TEXT")
    private String decisionArbitrage;

    @Column(name = "arbitre_id")
    private UUID arbitreId;

    @Column(name = "arbitre_nom", length = 200)
    private String arbitreNom;

    @Column(name = "date_arbitrage")
    private LocalDate dateArbitrage;

    @Column(name = "cloture", nullable = false)
    private boolean cloture;

    @Column(name = "date_cloture")
    private LocalDate dateCloture;

    @Column(name = "observations", columnDefinition = "TEXT")
    private String observations;

    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
