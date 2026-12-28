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

/** Une ligne du plan qui répond à une exigence. */
@Entity
@Table(name = "pip_plan_prise_en_compte",
        indexes = {
                @Index(name = "idx_plan_direction",  columnList = "direction_id"),
                @Index(name = "idx_plan_exigence",   columnList = "exigence_id"),
                @Index(name = "idx_plan_pi",          columnList = "partie_interessee_id")
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class PlanPriseEnCompte extends AuditEntity {

    @Column(name = "exigence_id", nullable = false)
    private UUID exigenceId;

    @Column(name = "exigence_reference", length = 20, nullable = false)
    private String exigenceReference;

    @Column(name = "partie_interessee_id", nullable = false)
    private UUID partieInteresseeId;

    @Column(name = "partie_interessee_denomination", length = 200, nullable = false)
    private String partieInteresseeDenomination;

    @Column(name = "action", length = 300, nullable = false)
    private String action;

    @Column(name = "detail", columnDefinition = "TEXT")
    private String detail;

    @Column(name = "responsable_id")
    private UUID responsableId;

    @Column(name = "responsable_nom", length = 200)
    private String responsableNom;

    @Column(name = "date_echeance", nullable = false)
    private LocalDate dateEcheance;

    @Column(name = "date_realisation")
    private LocalDate dateRealisation;

    @Column(name = "realise", nullable = false)
    private boolean realise;

    @Column(name = "observations", columnDefinition = "TEXT")
    private String observations;

    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
