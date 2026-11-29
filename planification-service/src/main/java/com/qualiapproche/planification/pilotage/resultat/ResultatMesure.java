package com.qualiapproche.planification.pilotage.resultat;

import com.qualiapproche.common.base.AuditEntity;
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
    @Column(name = "statut", nullable = false, length = 10)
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

    /** Une décision prise à l'écran et son rappel par le courtier ne s'écrasent pas l'un l'autre. */
    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
