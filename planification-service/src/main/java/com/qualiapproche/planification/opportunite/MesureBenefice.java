package com.qualiapproche.planification.opportunite;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Une mesure datée du bénéfice et la jauge calculée avec les base et cible alors en vigueur. */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "mesure_benefice")
public class MesureBenefice extends AuditEntity {

    @Column(name = "opportunite_id", nullable = false)
    private UUID opportuniteId;

    @Column(name = "mesure_le", nullable = false)
    private LocalDate mesureLe;

    @Column(name = "valeur", nullable = false, precision = 19, scale = 4)
    private BigDecimal valeur;

    @Column(name = "jauge", nullable = false, precision = 5, scale = 2)
    private BigDecimal jauge;

    @Column(name = "commentaire", columnDefinition = "text")
    private String commentaire;
}
