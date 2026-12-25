package com.qualiapproche.contexte.pip.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.pip.enumeration.TypeCircuitPI;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "pip_instance_circuit",
        indexes = {
                @Index(name = "idx_instance_circuit_pi", columnList = "direction_id,partie_interessee_id"),
                @Index(name = "idx_instance_circuit_statut", columnList = "direction_id,statut")
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class InstanceCircuitPI extends AuditEntity {

    @Column(name = "partie_interessee_id", nullable = false)
    private UUID partieInteresseeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_circuit", length = 50, nullable = false)
    private TypeCircuitPI typeCircuit;

    @Column(name = "workflow_instance_id")
    private UUID workflowInstanceId;

    @Column(name = "etape_courante", length = 10)
    private String etapeCourante;

    @Column(name = "etape_courante_libelle", length = 100)
    private String etapeCouranteLibelle;

    @Column(name = "date_ouverture", nullable = false)
    private LocalDateTime dateOuverture;

    @Column(name = "date_cloture")
    private LocalDateTime dateCloture;

    @Column(name = "statut", length = 20, nullable = false)
    private String statut;

    @Column(name = "observations", columnDefinition = "TEXT")
    private String observations;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    public boolean estActif() {
        return dateCloture == null;
    }

    public void clore(String statut) {
        this.dateCloture = LocalDateTime.now();
        this.statut = statut;
    }
}
