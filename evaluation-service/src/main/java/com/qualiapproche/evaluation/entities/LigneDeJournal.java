package com.qualiapproche.evaluation.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.evaluation.enumeration.ActionJournal;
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
 * Une ligne de l'historique d'un audit : quelle action, quel champ, avant et après.
 *
 * <p>L'auteur et la date sont ceux d'{@link AuditEntity}. Aucun point d'entrée ne l'écrit ni ne
 * l'efface. L'audit n'est qu'un identifiant, sans clé étrangère : sa suppression garde sa trace.</p>
 */
@Getter
@Setter
@Entity
@NoArgsConstructor
@Table(name = "journal_audit")
public class LigneDeJournal extends AuditEntity {

    @Column(name = "audit_id", nullable = false)
    private UUID auditId;

    @Column(name = "audit_reference", length = 60)
    private String auditReference;

    /** « Audit », « Plan d'audit », « Rapport ». */
    @Column(name = "objet", nullable = false, length = 30)
    private String objet;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 20)
    private ActionJournal action;

    @Column(name = "champ", length = 60)
    private String champ;

    @Column(name = "ancienne_valeur", columnDefinition = "TEXT")
    private String ancienneValeur;

    @Column(name = "nouvelle_valeur", columnDefinition = "TEXT")
    private String nouvelleValeur;

    @Column(name = "motif", columnDefinition = "TEXT")
    private String motif;
}
