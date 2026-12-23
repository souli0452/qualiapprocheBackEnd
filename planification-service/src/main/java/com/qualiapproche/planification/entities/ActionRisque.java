package com.qualiapproche.planification.entities;

import com.qualiapproche.planification.enumeration.TypeElementRO;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Une action du plan de traitement d'un risque. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "action_risque")
public class ActionRisque extends ActionDuRegistre {

    @Column(name = "risque_id", nullable = false)
    private UUID risqueId;

    @Override
    public UUID getDossierId() {
        return risqueId;
    }

    @Override
    public TypeElementRO getTypeDossier() {
        return TypeElementRO.RISQUE;
    }
}
