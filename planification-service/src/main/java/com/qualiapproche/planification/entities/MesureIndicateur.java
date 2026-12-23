package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.NiveauMesure;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "mesure_indicateur")
public class MesureIndicateur extends AuditEntity {

    @Column(name = "indicateur_id", nullable = false)
    private UUID indicateurId;

    @Column(name = "date_mesure", nullable = false)
    private LocalDate dateMesure;

    @Column(name = "valeur", nullable = false, precision = 19, scale = 4)
    private BigDecimal valeur;

    @Column(name = "commentaire", columnDefinition = "text")
    private String commentaire;

    @Enumerated(EnumType.STRING)
    @Column(name = "niveau", nullable = false, length = 20)
    private NiveauMesure niveau;
}
