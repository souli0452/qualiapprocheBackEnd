package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** L'action d'un autre enjeu, citée par celui-ci en lecture seule : elle n'avance pas son circuit (RG-ENJ-163). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_action_contributive")
public class ActionContributive extends AuditEntity {

    @Column(name = "enjeu_id", nullable = false)
    private UUID enjeuId;

    @Column(name = "action_id", nullable = false, updatable = false)
    private UUID actionId;
}
