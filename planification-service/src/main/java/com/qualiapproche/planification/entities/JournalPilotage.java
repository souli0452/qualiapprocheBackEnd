package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.ActionJournal;
import com.qualiapproche.planification.service.Journal;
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

/**
 * Une ligne du journal du pilotage (UC-25) : sur quel objet, quelle action, quel champ, avant et
 * après. L'auteur et la date sont ceux d'{@link AuditEntity}. Une ligne ne se modifie ni ne
 * s'efface : aucun point d'entrée ne l'écrit, seul {@link Journal} la crée.
 */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "journal_pilotage")
public class JournalPilotage extends AuditEntity {

    /** Le processus concerné : le journal se lit par processus. */
    @Column(name = "structure_id", nullable = false)
    private UUID structureId;

    /** La classe de l'objet : Objectif, Indicateur… */
    @Column(name = "entite_type", nullable = false, length = 50)
    private String entiteType;

    @Column(name = "entite_id", nullable = false)
    private UUID entiteId;

    /** Le code lisible de l'objet au moment de l'action (OBJ-GSI-01). */
    @Column(name = "entite_code", length = 30)
    private String entiteCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 20)
    private ActionJournal action;

    @Column(name = "champ", length = 50)
    private String champ;

    @Column(name = "ancienne_valeur", columnDefinition = "text")
    private String ancienneValeur;

    @Column(name = "nouvelle_valeur", columnDefinition = "text")
    private String nouvelleValeur;
}
