package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.Tendance;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

/** Un relevé de surveillance : ce qu'on observe d'un enjeu, à une date. Jamais modifié : le suivant s'ajoute. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_releve")
public class Releve extends AuditEntity {

    @Column(name = "enjeu_id", nullable = false, updatable = false)
    private UUID enjeuId;

    @Column(name = "date_releve", nullable = false)
    private LocalDate dateReleve;

    @Column(name = "constat", nullable = false, columnDefinition = "text")
    private String constat;

    @Enumerated(EnumType.STRING)
    @Column(name = "tendance", nullable = false, length = 15)
    private Tendance tendance;

    @Column(name = "sources", length = 500)
    private String sources;

    @Column(name = "changement_significatif", nullable = false)
    private boolean changementSignificatif;
}
