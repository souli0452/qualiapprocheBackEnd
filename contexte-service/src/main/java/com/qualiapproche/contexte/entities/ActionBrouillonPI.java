package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.NiveauPriorite;
import com.qualiapproche.contexte.enumeration.StatutActionPI;
import com.qualiapproche.contexte.enumeration.TypeActionPI;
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

/** Une action proposée pour une partie intéressée ; elle passe en cours quand une action réelle la porte. */
@Entity
@Table(name = "pip_action_brouillon",
        indexes = {
                @Index(name = "idx_action_brouillon_pi", columnList = "direction_id,partie_interessee_id"),
                @Index(name = "idx_action_brouillon_exi", columnList = "direction_id,exigence_id")
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class ActionBrouillonPI extends AuditEntity {

    @Column(name = "reference", length = 20, nullable = false)
    private String reference;

    @Column(name = "partie_interessee_id", nullable = false)
    private UUID partieInteresseeId;

    @Column(name = "exigence_id")
    private UUID exigenceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_action", length = 50, nullable = false)
    private TypeActionPI typeAction;

    @Column(name = "libelle", length = 300, nullable = false)
    private String libelle;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "responsable_id", nullable = false)
    private UUID responsableId;

    @Column(name = "date_echeance")
    private LocalDate dateEcheance;

    @Enumerated(EnumType.STRING)
    @Column(name = "priorite", length = 20, nullable = false)
    private NiveauPriorite priorite;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", length = 30, nullable = false)
    private StatutActionPI statut;

    @Column(name = "action_externe_id")
    private UUID actionExterneId;

    @Column(name = "observations", columnDefinition = "TEXT")
    private String observations;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    public boolean peutEtreModifiee() {
        return !statut.estFigee();
    }

    public void formaliser(UUID actionExterneId) {
        this.actionExterneId = actionExterneId;
        this.statut = StatutActionPI.EN_COURS;
    }
}
