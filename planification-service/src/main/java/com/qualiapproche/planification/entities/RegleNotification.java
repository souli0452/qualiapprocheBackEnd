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
 * Une règle de notification du module Risques (diagramme de classes : « RegleNotification —
 * règles N1 à N11 : événement, destinataires, canal »). Même modèle que le paramétrage des
 * notifications du module Audit : libellé, délai, destinataires, état ; le canal s'ajoute.
 */
@Getter
@Setter
@Entity
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "regle_notification_risque")
public class RegleNotification extends AuditEntity {

    /** Le code du catalogue (N1…N11), nul pour une règle créée librement. */
    @Column(name = "code", length = 10)
    private String code;

    /** L'événement déclencheur, en clair. */
    @Column(name = "libelle", nullable = false)
    private String libelle;

    /** Délai en jours lié à l'événement (J-N avant échéance, 0 sans délai). */
    @Column(name = "delai_jours", nullable = false)
    private int delaiJours;

    /** Rôles ou personnes à prévenir, séparés par des virgules. */
    @Column(name = "destinataires", columnDefinition = "TEXT")
    private String destinataires;

    /** Canal d'envoi : courriel, notification applicative… */
    @Column(name = "canal", length = 50)
    private String canal;

    @Column(name = "actif", nullable = false)
    private boolean actif;
}
