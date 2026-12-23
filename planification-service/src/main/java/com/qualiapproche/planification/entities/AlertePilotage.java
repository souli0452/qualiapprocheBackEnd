package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.ObjetCible;
import com.qualiapproche.planification.enumeration.StatutAlerte;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.UUID;

/** Une alerte détectée sur un objet du processus par une règle AL-01 à AL-09. */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "alerte_pilotage")
public class AlertePilotage extends AuditEntity {

    @Column(name = "type_alerte_id", nullable = false)
    private UUID typeAlerteId;

    /** Le code de la règle (AL-01…), gardé pour lire l'alerte sans relire le paramétrage. */
    @Column(name = "type_code", nullable = false, length = 30)
    private String typeCode;

    @Column(name = "niveau_alerte_id", nullable = false)
    private UUID niveauAlerteId;

    @Column(name = "structure_id", nullable = false)
    private UUID structureId;

    @Enumerated(EnumType.STRING)
    @Column(name = "objet_type", nullable = false, length = 30)
    private ObjetCible objetType;

    @Column(name = "objet_id", nullable = false)
    private UUID objetId;

    @Column(name = "message", nullable = false, length = 500)
    private String message;

    @Column(name = "date_detection", nullable = false)
    private LocalDateTime dateDetection;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 12)
    private StatutAlerte statut;

    @Column(name = "date_resolution")
    private LocalDateTime dateResolution;

    @Column(name = "traitee_par_id")
    private String traiteeParId;

    @Column(name = "traitee_par_nom")
    private String traiteeParNom;

    /** Vrai une fois la cloche et les courriels partis ; la ronde reprend celles qui ne l'ont pas été. */
    @Column(name = "notifiee", nullable = false)
    private boolean notifiee;

    /** La ronde des alertes et l'acquittement à l'écran ne s'écrasent pas l'un l'autre. */
    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
