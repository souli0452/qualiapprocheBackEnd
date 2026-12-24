package com.qualiapproche.contexte.pip.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.pip.enumeration.NatureExigence;
import com.qualiapproche.contexte.pip.enumeration.StatutExigence;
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

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "pip_exigence",
        indexes = {
                @Index(name = "idx_exi_direction",  columnList = "direction_id"),
                @Index(name = "idx_exi_pi",          columnList = "partie_interessee_id"),
                @Index(name = "idx_exi_statut",      columnList = "statut"),
                @Index(name = "idx_exi_reference",   columnList = "reference", unique = true)
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class ExigencePI extends AuditEntity {

    @Column(name = "reference", length = 20, nullable = false, unique = true)
    private String reference;

    /** Clé étrangère logique — pas de FK SQL */
    @Column(name = "partie_interessee_id", nullable = false)
    private UUID partieInteresseeId;

    @Column(name = "partie_interessee_denomination", length = 200, nullable = false)
    private String partieInteresseeDenomination;

    @Column(name = "libelle", length = 300, nullable = false)
    private String libelle;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", length = 20, nullable = false)
    private NatureExigence nature;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", length = 20, nullable = false)
    private StatutExigence statut;

    @Column(name = "date_echeance")
    private LocalDate dateEcheance;

    @Column(name = "priorite")
    private Integer priorite;

    @Column(name = "arbitrage_direction_requis", nullable = false)
    private boolean arbitrageDirectionRequis;

    @Column(name = "motif_obsolescence", length = 500)
    private String motifObsolescence;

    @Column(name = "observations", columnDefinition = "TEXT")
    private String observations;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    public boolean peutEtreModifiee() {
        return statut != null && statut.modifiable();
    }
}
