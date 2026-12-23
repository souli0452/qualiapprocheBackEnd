package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.StatutResultat;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * La valeur mesurée d'un indicateur pour une période : une seule par période, corrigée sur place
 * après un rejet (l'ancienne valeur passe au journal).
 */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "resultat_mesure")
public class ResultatMesure extends AuditEntity {

    @Column(name = "periode_mesure_id", nullable = false)
    private UUID periodeMesureId;

    @Column(name = "indicateur_id", nullable = false)
    private UUID indicateurId;

    /** Le processus de l'indicateur, recopié pour les lectures par processus. */
    @Column(name = "structure_id", nullable = false)
    private UUID structureId;

    @Column(name = "valeur", nullable = false, precision = 12, scale = 4)
    private BigDecimal valeur;

    @Column(name = "commentaire", columnDefinition = "text")
    private String commentaire;

    @Column(name = "facteurs_contribution", columnDefinition = "text")
    private String facteursContribution;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 25)
    private StatutResultat statut;

    @Column(name = "saisi_par_id", nullable = false)
    private String saisiParId;

    @Column(name = "saisi_par_nom")
    private String saisiParNom;

    @Column(name = "date_saisie", nullable = false)
    private LocalDateTime dateSaisie;

    @Column(name = "date_soumission")
    private LocalDateTime dateSoumission;

    @Column(name = "valide_par_id")
    private String valideParId;

    @Column(name = "valide_par_nom")
    private String valideParNom;

    @Column(name = "date_validation")
    private LocalDateTime dateValidation;

    /** Le motif du dernier rejet. */
    @Column(name = "motif_rejet", columnDefinition = "text")
    private String motifRejet;

    /** La version de la période : 1 à la première saisie, une de plus par demande de rectification. */
    @Column(name = "numero_version", nullable = false)
    private int numeroVersion;

    /** Pour une demande de rectification : la version qu'elle remplace. */
    @Column(name = "rectifie_id")
    private UUID rectifieId;

    @Column(name = "motif_rectification", columnDefinition = "text")
    private String motifRectification;

    /** Validé par le pilote qui l'avait saisi lui-même. */
    @Column(name = "auto_valide", nullable = false)
    private boolean autoValide;

    /** Demande de rectification du pilote lui-même : c'est le responsable qualité qui décide. */
    @Column(name = "decision_qualite", nullable = false)
    private boolean decisionQualite;

    /** Double validation : l'autorité qui a confirmé la validation du pilote. */
    @Column(name = "confirme_par_id")
    private String confirmeParId;

    @Column(name = "confirme_par_nom")
    private String confirmeParNom;

    @Column(name = "date_confirmation")
    private LocalDateTime dateConfirmation;

    /** Une demande de rectification, en cours ou décidée. */
    public boolean estUneRectification() {
        return rectifieId != null;
    }

    /**
     * La version courante de sa période : celle qui compte, ou celle qu'on saisit encore. Une
     * demande de rectification en cours ne l'est pas — l'ancienne valeur compte jusqu'à la décision.
     */
    public boolean estCourant() {
        return switch (statut) {
            case VALIDE, EN_RECTIFICATION -> true;
            case BROUILLON, SOUMIS, A_CONFIRMER, REJETE -> rectifieId == null;
            case RECTIFIE, RECTIFICATION_REFUSEE -> false;
        };
    }

    /** Une décision prise à l'écran et son rappel par le courtier ne s'écrasent pas l'un l'autre. */
    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
