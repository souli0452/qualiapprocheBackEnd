package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.NatureAlerte;
import com.qualiapproche.planification.enumeration.StatutAlerteSurveillance;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "alerte_surveillance")
public class AlerteSurveillance extends AuditEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", nullable = false, length = 40)
    private NatureAlerte nature;

    @Enumerated(EnumType.STRING)
    @Column(name = "element_type", nullable = false, length = 20)
    private TypeElementRO elementType;

    @Column(name = "element_id", nullable = false)
    private UUID elementId;

    @Column(name = "source", nullable = false)
    private String source;

    @Column(name = "detail", nullable = false, columnDefinition = "text")
    private String detail;

    @Column(name = "responsable_id")
    private String responsableId;

    @Column(name = "cle_unicite", nullable = false, unique = true)
    private String cleUnicite;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 30)
    private StatutAlerteSurveillance statut = StatutAlerteSurveillance.OUVERTE;

    @Column(name = "classement_motif", columnDefinition = "text")
    private String classementMotif;

    @Column(name = "classe_le")
    private Instant classeLe;

    @Column(name = "classe_par")
    private String classePar;
}
