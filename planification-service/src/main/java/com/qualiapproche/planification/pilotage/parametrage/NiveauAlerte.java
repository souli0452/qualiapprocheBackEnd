package com.qualiapproche.planification.pilotage.parametrage;

import com.qualiapproche.common.parametrage.ParametreBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/** Un niveau de gravité d'alerte (Critique, Élevé, Moyen, Info) : son rang et ses canaux de notification. */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "niveau_alerte")
public class NiveauAlerte extends ParametreBase {

    /** Couleur de l'alerte, #RRGGBB. */
    @Column(name = "couleur", length = 7, nullable = false)
    private String couleur;

    /** Rang de tri, la plus grave en premier. */
    @Column(name = "rang", nullable = false)
    private int rang;

    /** Notifier dans la cloche de QUALI SIRA. */
    @Column(name = "notifier_cloche", nullable = false)
    private boolean notifierCloche;

    /** Envoyer un courriel au pilote et au copilote. */
    @Column(name = "notifier_email", nullable = false)
    private boolean notifierEmail;
}
