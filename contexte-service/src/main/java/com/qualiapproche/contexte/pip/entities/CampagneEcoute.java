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

@Entity
@Table(name = "pip_campagne_ecoute",
        indexes = {
                @Index(name = "idx_ce_direction", columnList = "direction_id")
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class CampagneEcoute extends AuditEntity {

    @Column(name = "libelle", length = 200, nullable = false)
    private String libelle;

    @Column(name = "objectif", columnDefinition = "TEXT")
    private String objectif;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin")
    private LocalDate dateFin;

    @Column(name = "cloturee", nullable = false)
    private boolean cloturee;

    @Column(name = "bilan", columnDefinition = "TEXT")
    private String bilan;

    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
