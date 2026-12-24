package com.qualiapproche.contexte.pip.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.pip.enumeration.TypeInteraction;
import com.qualiapproche.contexte.pip.enumeration.TypeRelance;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "pip_interaction",
        indexes = {
                @Index(name = "idx_int_direction", columnList = "direction_id"),
                @Index(name = "idx_int_pi",         columnList = "partie_interessee_id"),
                @Index(name = "idx_int_campagne",   columnList = "campagne_id")
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class Interaction extends AuditEntity {

    @Column(name = "partie_interessee_id", nullable = false)
    private UUID partieInteresseeId;

    @Column(name = "partie_interessee_denomination", length = 200, nullable = false)
    private String partieInteresseeDenomination;

    @Column(name = "campagne_id")
    private UUID campagneId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_interaction", length = 20, nullable = false)
    private TypeInteraction typeInteraction;

    @Column(name = "date_interaction", nullable = false)
    private LocalDate dateInteraction;

    @Column(name = "objet", length = 300, nullable = false)
    private String objet;

    @Column(name = "compte_rendu", columnDefinition = "TEXT")
    private String compteRendu;

    @Column(name = "est_relance", nullable = false)
    private boolean estRelance;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_relance", length = 20)
    private TypeRelance typeRelance;

    @Column(name = "observations", columnDefinition = "TEXT")
    private String observations;
}
