package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.EtapeQuestionNc;
import com.qualiapproche.planification.enumeration.QualifieurRemontee;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Les paramètres de réception des remontées NC (diagramme de classes : « ParametreRemontee —
 * etapeNC, obligatoire, qualifieur, délai, retourNC »). Une ligne par direction ; les valeurs
 * livrées reprennent les défauts de la maquette.
 */
@Getter
@Setter
@Entity
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "parametres_remontee")
public class ParametresRemontee extends AuditEntity {

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "etape_question", nullable = false, length = 20)
    private EtapeQuestionNc etapeQuestion = EtapeQuestionNc.SUIVI_RQ;

    /** La réponse Oui/Non est-elle obligatoire pour clôturer la NC ? */
    @Builder.Default
    @Column(name = "reponse_obligatoire", nullable = false)
    private boolean reponseObligatoire = true;

    /** Renvoyer la décision de qualification à la fiche NC (crée un RetourNC). */
    @Builder.Default
    @Column(name = "renvoyer_decision_nc", nullable = false)
    private boolean renvoyerDecisionNc = true;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "qualifieur", nullable = false, length = 30)
    private QualifieurRemontee qualifieur = QualifieurRemontee.RESPONSABLE_RISQUES;

    /** Délai de qualification, en jours. */
    @Builder.Default
    @Column(name = "delai_qualification_jours", nullable = false)
    private int delaiQualificationJours = 15;

    /** Autres sources à terme : constatations d'audit. */
    @Builder.Default
    @Column(name = "source_audit", nullable = false)
    private boolean sourceAudit = false;

    /** Autres sources à terme : réclamations. */
    @Builder.Default
    @Column(name = "source_reclamation", nullable = false)
    private boolean sourceReclamation = false;
}
