package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.util.LinkedHashMap;
import java.util.Map;

/** Un critère de la grille de pertinence ; les poids des critères actifs totalisent 100. */
@Entity
@Table(name = "pip_critere_pertinence",
        indexes = {
                @Index(name = "idx_cp_direction", columnList = "direction_id")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_cp_code_direction", columnNames = {"code", "direction_id"})
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class CriterePertinence extends AuditEntity {

    @Column(name = "code", length = 10, nullable = false)
    private String code;

    @Column(name = "libelle", length = 200, nullable = false)
    private String libelle;

    @Column(name = "aide", columnDefinition = "TEXT")
    private String aide;

    /** Poids de 1 à 100 (somme des critères actifs = 100) */
    @Column(name = "poids", nullable = false)
    private int poids;

    /** Si vrai : une note >= 3 sur ce critère rend la PI pertinente de droit. */
    @Column(name = "determinant", nullable = false)
    private boolean determinant;

    @Column(name = "actif", nullable = false)
    private boolean actif;

    @Column(name = "ordre", nullable = false)
    private int ordre;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** Ce que le journal compare d'un réglage à l'autre. */
    public Map<String, Object> releve() {
        Map<String, Object> releve = new LinkedHashMap<>();
        releve.put("libelle", libelle);
        releve.put("aide", aide);
        releve.put("poids", poids);
        releve.put("determinant", determinant);
        releve.put("actif", actif);
        releve.put("ordre", ordre);
        return releve;
    }
}
