package com.qualiapproche.planification.entities;

import com.qualiapproche.common.parametrage.ParametreBase;
import com.qualiapproche.planification.enumeration.UniteSeuil;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.util.UUID;

/** Une règle d'alerte (AL-01 à AL-09) : le seuil qui la déclenche et le niveau qu'elle porte. */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "type_alerte")
public class TypeAlerte extends ParametreBase {

    /** Niveau attribué aux alertes de cette règle. */
    @Column(name = "niveau_alerte_id", nullable = false)
    private UUID niveauAlerteId;

    /** Valeur de déclenchement, en périodes ou en jours. */
    @Column(name = "seuil", nullable = false)
    private int seuil;

    /** Unité du seuil : PERIODES ou JOURS. */
    @Enumerated(EnumType.STRING)
    @Column(name = "unite_seuil", length = 10, nullable = false)
    private UniteSeuil uniteSeuil;

    /** Texte du bouton d'action proposé. */
    @Column(name = "action_recommandee", length = 150)
    private String actionRecommandee;
}
