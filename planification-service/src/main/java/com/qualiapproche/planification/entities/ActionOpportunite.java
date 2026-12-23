package com.qualiapproche.planification.entities;

import com.qualiapproche.planification.enumeration.TypeElementRO;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** Une action qui concrétise une opportunité. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "action_opportunite")
public class ActionOpportunite extends ActionDuRegistre {

    @Column(name = "opportunite_id", nullable = false)
    private UUID opportuniteId;

    @Override
    public UUID getDossierId() {
        return opportuniteId;
    }

    @Override
    public TypeElementRO getTypeDossier() {
        return TypeElementRO.OPPORTUNITE;
    }
}
