package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.DecisionTraitement;
import com.qualiapproche.contexte.enumeration.DomaineExigence;
import com.qualiapproche.contexte.enumeration.ModePriseEnCompte;
import com.qualiapproche.contexte.enumeration.NiveauPriorite;
import com.qualiapproche.contexte.enumeration.NiveauSatisfaction;
import com.qualiapproche.contexte.enumeration.SourceInformation;
import com.qualiapproche.contexte.enumeration.StatutExigence;
import com.qualiapproche.contexte.enumeration.TypeExigence;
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

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Un besoin ou une attente d'une partie intéressée (ISO 9001 §4.2). */
@Entity
@Table(name = "pip_exigence",
        indexes = {
                @Index(name = "idx_exi_direction",  columnList = "direction_id"),
                @Index(name = "idx_exi_pi",          columnList = "partie_interessee_id"),
                @Index(name = "idx_exi_statut",      columnList = "statut"),
                @Index(name = "idx_exi_reference",   columnList = "reference", unique = true)
        })
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class ExigencePI extends AuditEntity {

    @Column(name = "reference", length = 20, nullable = false, unique = true)
    private String reference;

    @Column(name = "partie_interessee_id", nullable = false)
    private UUID partieInteresseeId;

    @Column(name = "partie_interessee_denomination", length = 200, nullable = false)
    private String partieInteresseeDenomination;

    @Column(name = "libelle", length = 300, nullable = false)
    private String libelle;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_exigence", length = 20, nullable = false)
    private TypeExigence type;

    @Enumerated(EnumType.STRING)
    @Column(name = "domaine", length = 25)
    private DomaineExigence domaine;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", length = 25)
    private SourceInformation source;

    @Column(name = "reference_texte", length = 300)
    private String referenceTexte;

    @Column(name = "date_application")
    private LocalDate dateApplication;

    @Column(name = "lie_climat", nullable = false)
    private boolean lieClimat;

    @Column(name = "pertinente", nullable = false)
    private boolean pertinente;

    @Column(name = "motif_non_pertinence", length = 500)
    private String motifNonPertinence;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision_traitement", length = 15)
    private DecisionTraitement decisionTraitement;

    @Column(name = "motif_non_traitement", columnDefinition = "TEXT")
    private String motifNonTraitement;

    @Column(name = "processus_porteur_id")
    private UUID processusPorteurId;

    @Column(name = "responsable_exigence_id")
    private UUID responsableExigenceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode_prise_en_compte", length = 15)
    private ModePriseEnCompte modePriseEnCompte;

    @Enumerated(EnumType.STRING)
    @Column(name = "satisfaction", length = 20)
    private NiveauSatisfaction satisfaction;

    @Column(name = "methode_mesure", length = 300)
    private String methodeMesure;

    @Enumerated(EnumType.STRING)
    @Column(name = "priorite", length = 10)
    private NiveauPriorite priorite;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", length = 20, nullable = false)
    private StatutExigence statut;

    @Column(name = "date_echeance")
    private LocalDate dateEcheance;

    @Column(name = "arbitrage_direction_requis", nullable = false)
    private boolean arbitrageDirectionRequis;

    @Column(name = "motif_obsolescence", length = 500)
    private String motifObsolescence;

    @Column(name = "observations", columnDefinition = "TEXT")
    private String observations;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** Ce que le journal compare d'une modification à l'autre. */
    public Map<String, Object> releve() {
        Map<String, Object> releve = new LinkedHashMap<>();
        releve.put("libelle", libelle);
        releve.put("description", description);
        releve.put("dateEcheance", dateEcheance);
        releve.put("priorite", priorite);
        releve.put("responsableExigenceId", responsableExigenceId);
        releve.put("observations", observations);
        return releve;
    }

    public boolean peutEtreModifiee() {
        return statut != null && statut.modifiable();
    }
}
