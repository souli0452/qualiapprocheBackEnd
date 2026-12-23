package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.NatureRepere;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Une orientation stratégique ou un résultat attendu du système de management. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_repere")
public class Repere extends AuditEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", nullable = false, length = 20)
    private NatureRepere nature;

    @Column(name = "code", nullable = false, length = 20)
    private String code;

    @Column(name = "libelle", nullable = false)
    private String libelle;

    /** L'échéance d'une orientation, en clair (« 2026-2028 »). */
    @Column(name = "horizon", length = 50)
    private String horizon;

    @Column(name = "actif", nullable = false)
    private boolean actif = true;

    @Column(name = "ordre", nullable = false)
    private int ordre;
}
