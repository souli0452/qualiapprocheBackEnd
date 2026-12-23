package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.service.Journal;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/**
 * Une ligne du journal du module : sur quel objet, quelle action, quel champ, avant et après.
 * L'auteur et la date sont ceux d'{@link AuditEntity}. Aucun point d'entrée ne l'écrit ni ne
 * l'efface : seul {@link Journal} la crée (RG-ENJ-100).
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_journal")
public class LigneDeJournal extends AuditEntity {

    @Column(name = "entite_type", nullable = false, length = 50)
    private String entiteType;

    @Column(name = "entite_id", nullable = false)
    private UUID entiteId;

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
