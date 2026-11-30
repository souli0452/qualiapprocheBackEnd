package com.qualiapproche.planification.pilotage.indicateur;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.UUID;

/** Une période attendue de mesure d'un indicateur (« Oct. 2026 »), générée d'après sa fréquence. */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "periode_mesure")
public class PeriodeMesure extends AuditEntity {

    @Column(name = "indicateur_id", nullable = false)
    private UUID indicateurId;

    @Column(name = "libelle", nullable = false, length = 50)
    private String libelle;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    /** Date limite de saisie : fin de période + délai. */
    @Column(name = "date_echeance", nullable = false)
    private LocalDate dateEcheance;
}
