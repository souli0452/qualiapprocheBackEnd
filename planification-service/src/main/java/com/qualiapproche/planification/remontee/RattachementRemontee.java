package com.qualiapproche.planification.remontee;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "remontee_rattachement")
public class RattachementRemontee extends AuditEntity {

    @Column(name = "proposition_id", nullable = false)
    private UUID propositionId;

    @Column(name = "risque_id", nullable = false)
    private UUID risqueId;

    @Column(name = "non_conformite_id", nullable = false)
    private UUID nonConformiteId;

    @Column(name = "numero_nc", nullable = false, length = 100)
    private String numeroNc;

    @Column(name = "cause", columnDefinition = "text")
    private String cause;

    @Column(name = "rattache_le", nullable = false)
    private Instant rattacheLe;
}
