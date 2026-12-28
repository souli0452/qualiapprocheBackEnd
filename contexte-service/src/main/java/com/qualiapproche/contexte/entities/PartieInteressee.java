package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.Attitude;
import com.qualiapproche.contexte.enumeration.FrequenceEchange;
import com.qualiapproche.contexte.enumeration.MethodePertinence;
import com.qualiapproche.contexte.enumeration.NaturePI;
import com.qualiapproche.contexte.enumeration.NiveauPriorite;
import com.qualiapproche.contexte.enumeration.Pertinence;
import com.qualiapproche.contexte.enumeration.ResultatProposePI;
import com.qualiapproche.contexte.enumeration.StatutPI;
import com.qualiapproche.contexte.enumeration.StrategieRelation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Une partie intéressée de l'organisme (ISO 9001 §4.2). */
@Entity
@Table(name = "pip_partie_interessee",
        indexes = {
                @Index(name = "idx_pi_direction",  columnList = "direction_id"),
                @Index(name = "idx_pi_statut",     columnList = "statut"),
                @Index(name = "idx_pi_reference",  columnList = "reference", unique = true)
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class PartieInteressee extends AuditEntity {

    @Column(name = "reference", length = 20, nullable = false, unique = true)
    private String reference;

    @Column(name = "denomination", length = 200, nullable = false)
    private String denomination;

    @Column(name = "acronyme", length = 20)
    private String acronyme;

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", length = 30, nullable = false)
    private NaturePI nature;

    @Column(name = "categorie_id")
    private UUID categorieId;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "segments", columnDefinition = "TEXT")
    private String segments;

    @Column(name = "secteur_activite", length = 100)
    private String secteurActivite;

    @Column(name = "pays", length = 80)
    private String pays;

    @Column(name = "site_web", length = 255)
    private String siteWeb;

    @Column(name = "coordonnees", length = 500)
    private String coordonnees;

    @Column(name = "interlocuteur", length = 200)
    private String interlocuteur;

    @Column(name = "fournisseur_ref_id")
    private UUID fournisseurRefId;

    @Column(name = "fournisseur_lib", length = 200)
    private String fournisseurLib;

    @Column(name = "responsable_id")
    private UUID responsableId;

    @Column(name = "responsable_surveillance_id")
    private UUID responsableSurveillanceId;

    @Column(name = "pouvoir")
    private Integer pouvoir;

    @Column(name = "interet")
    private Integer interet;

    @Enumerated(EnumType.STRING)
    @Column(name = "attitude", length = 20)
    private Attitude attitude;

    @Enumerated(EnumType.STRING)
    @Column(name = "strategie_relation", length = 30)
    private StrategieRelation strategieRelation;

    @Column(name = "motif_strategie", columnDefinition = "TEXT")
    private String motifStrategie;

    @Column(name = "canaux", columnDefinition = "TEXT")
    private String canaux;

    @Enumerated(EnumType.STRING)
    @Column(name = "frequence_echange", length = 20)
    private FrequenceEchange frequenceEchange;

    @Enumerated(EnumType.STRING)
    @Column(name = "methode_evaluation", length = 30)
    private MethodePertinence methodeEvaluation;

    @Column(name = "score", precision = 5, scale = 2)
    private BigDecimal score;

    @Enumerated(EnumType.STRING)
    @Column(name = "resultat_propose", length = 20)
    private ResultatProposePI resultatPropose;

    @Enumerated(EnumType.STRING)
    @Column(name = "pertinence", length = 20)
    private Pertinence pertinence;

    @Column(name = "justification", columnDefinition = "TEXT")
    private String justification;

    @Enumerated(EnumType.STRING)
    @Column(name = "priorite", length = 10)
    private NiveauPriorite priorite;

    @Column(name = "confidentiel", nullable = false)
    private boolean confidentiel;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", length = 20, nullable = false)
    private StatutPI statut;

    @Column(name = "date_prochaine_revue")
    private LocalDate dateProchainerRevue;

    @Column(name = "derniere_revue")
    private LocalDate derniereRevue;

    @Column(name = "archive", nullable = false)
    private boolean archive;

    @Column(name = "motif_archivage", length = 500)
    private String motifArchivage;

    @Column(name = "motif_rejet", length = 500)
    private String motifRejet;

    @Column(name = "observations", columnDefinition = "TEXT")
    private String observations;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    public boolean peutEtreModifiee() {
        return statut != null && statut.modifiable() && !archive;
    }

    /** Le pouvoir et l'intérêt notés, et ce qu'ils proposent ; un choix fait à la main est conservé. */
    public void situer(int nouveauPouvoir, int nouvelInteret) {
        boolean dejaSituee = pouvoir != null && interet != null;
        if (strategieRelation == null || dejaSituee && strategieRelation == StrategieRelation.proposee(pouvoir, interet)) {
            strategieRelation = StrategieRelation.proposee(nouveauPouvoir, nouvelInteret);
        }
        if (priorite == null || dejaSituee && priorite == NiveauPriorite.proposee(pouvoir, interet)) {
            priorite = NiveauPriorite.proposee(nouveauPouvoir, nouvelInteret);
        }
        this.pouvoir = nouveauPouvoir;
        this.interet = nouvelInteret;
    }

    /** Ce que le journal compare d'une modification à l'autre. */
    public Map<String, Object> releve() {
        Map<String, Object> releve = new LinkedHashMap<>();
        releve.put("denomination", denomination);
        releve.put("acronyme", acronyme);
        releve.put("secteurActivite", secteurActivite);
        releve.put("pays", pays);
        releve.put("siteWeb", siteWeb);
        releve.put("coordonnees", coordonnees);
        releve.put("interlocuteur", interlocuteur);
        releve.put("confidentiel", confidentiel);
        releve.put("responsableId", responsableId);
        releve.put("responsableSurveillanceId", responsableSurveillanceId);
        releve.put("strategieRelation", strategieRelation);
        releve.put("priorite", priorite);
        releve.put("score", score == null ? null : score.stripTrailingZeros().toPlainString());
        releve.put("pertinence", pertinence);
        releve.put("statut", statut);
        releve.put("dateProchaineRevue", dateProchainerRevue);
        releve.put("observations", observations);
        return releve;
    }

    /**
     * Applique le résultat d'une évaluation de pertinence.
     * Seuils configurables : PERTINENTE ≥ seuilPertinente, A_REEXAMINER ≥ seuilAReexaminer.
     */
    public void qualifier(BigDecimal scoreCalcule, boolean pertinenteDeDroit,
                          int seuilPertinente, int seuilAReexaminer) {
        this.score = scoreCalcule;
        int scoreEntier = scoreCalcule.setScale(0, RoundingMode.HALF_UP).intValue();
        if (pertinenteDeDroit || scoreEntier >= seuilPertinente) {
            this.pertinence = Pertinence.PERTINENTE;
        } else if (scoreEntier >= seuilAReexaminer) {
            this.pertinence = Pertinence.A_REEXAMINER;
        } else {
            this.pertinence = Pertinence.NON_PERTINENTE;
        }
        this.statut = StatutPI.A_VALIDER;
    }
}
