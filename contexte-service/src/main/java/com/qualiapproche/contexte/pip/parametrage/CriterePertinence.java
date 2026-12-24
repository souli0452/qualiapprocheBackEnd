package com.qualiapproche.contexte.pip.parametrage;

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

@Entity
@Table(name = "pip_critere_pertinence",
        indexes = {
                @Index(name = "idx_cp_direction", columnList = "direction_id"),
                @Index(name = "idx_cp_code",      columnList = "code", unique = true)
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class CriterePertinence extends AuditEntity {

    /** Code court C1..C5 */
    @Column(name = "code", length = 10, nullable = false, unique = true)
    private String code;

    @Column(name = "libelle", length = 200, nullable = false)
    private String libelle;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /** Poids de 1 à 100 (somme des critères actifs = 100) */
    @Column(name = "poids", nullable = false)
    private int poids;

    @Column(name = "actif", nullable = false)
    private boolean actif;

    @Column(name = "ordre", nullable = false)
    private int ordre;

    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
