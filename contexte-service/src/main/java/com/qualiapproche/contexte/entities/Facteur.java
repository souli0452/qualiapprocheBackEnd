package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.Dimension;
import com.qualiapproche.contexte.enumeration.Horizon;
import com.qualiapproche.contexte.enumeration.SensInfluence;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Un facteur relevé dans une case de l'analyse ; promu ou rattaché, il garde son enjeu pour toujours (RG-ENJ-031). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_facteur")
public class Facteur extends AuditEntity {

    @Column(name = "analyse_id", nullable = false, updatable = false)
    private UUID analyseId;

    @Enumerated(EnumType.STRING)
    @Column(name = "dimension", nullable = false, length = 20)
    private Dimension dimension;

    /** Le code de la case et un rang : {@code S-02} (RG-ENJ-003). */
    @Column(name = "code", nullable = false, length = 10)
    private String code;

    @Column(name = "libelle", nullable = false, length = 200)
    private String libelle;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "sens", length = 15)
    private SensInfluence sens;

    @Enumerated(EnumType.STRING)
    @Column(name = "horizon", length = 10)
    private Horizon horizon;

    /** L'importance relative, de 1 à 3, pour ordonner la case. */
    @Column(name = "niveau")
    private Integer niveau;

    @Column(name = "enjeu_id")
    private UUID enjeuId;
}
