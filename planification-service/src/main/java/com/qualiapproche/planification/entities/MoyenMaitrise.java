package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.EfficaciteMoyen;
import com.qualiapproche.planification.enumeration.TypeMoyenMaitrise;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.util.UUID;

/**
 * Un moyen de maîtrise existant d'un risque (US-12) : ce qui est déjà en place — procédure,
 * contrôle, équipement — et l'efficacité qu'on lui reconnaît. Il éclaire la cotation actuelle et
 * se réévalue à chaque revue.
 */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "moyen_maitrise")
public class MoyenMaitrise extends AuditEntity {

    @Column(name = "risque_id", nullable = false)
    private UUID risqueId;

    @Column(name = "intitule", nullable = false)
    private String intitule;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 15)
    private TypeMoyenMaitrise type;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "efficacite", nullable = false, length = 15)
    private EfficaciteMoyen efficacite = EfficaciteMoyen.NON_EVALUEE;

    /** La procédure, l'instruction ou l'enregistrement qui le décrit. */
    @Column(name = "document_reference")
    private String documentReference;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
