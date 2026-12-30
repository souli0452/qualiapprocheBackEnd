package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Une stratégie de traitement d'un risque (écran « Stratégies de traitement » de la maquette,
 * ISO 31000 §6.5.2) : son libellé, sa correspondance norme, et si elle impose un plan d'action
 * — « Accepter » n'en ouvre pas, la décision est à valider. Le catalogue est livré, chaque
 * direction l'adapte ; une stratégie désactivée ne se propose plus sur les fiches.
 */
@Getter
@Setter
@Entity
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "strategie_traitement")
public class StrategieTraitement extends AuditEntity {

    /** Le code stable : EVITER, REDUIRE, PARTAGER, ACCEPTER. */
    @Column(name = "code", nullable = false, length = 20)
    private String code;

    @Column(name = "libelle", nullable = false)
    private String libelle;

    /** La correspondance ISO 31000 (6.5.2), en clair. */
    @Column(name = "correspondance_iso", columnDefinition = "text")
    private String correspondanceIso;

    /** Vrai : la stratégie impose un plan d'action ; faux : acceptation à valider, sans plan. */
    @Column(name = "action_obligatoire", nullable = false)
    private boolean actionObligatoire;

    /** Une stratégie désactivée ne se propose plus sur les fiches risque. */
    @Column(name = "actif", nullable = false)
    private boolean actif;

    @Column(name = "ordre", nullable = false)
    private int ordre;
}
