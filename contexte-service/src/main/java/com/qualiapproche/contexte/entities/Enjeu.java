package com.qualiapproche.contexte.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.contexte.enumeration.Horizon;
import com.qualiapproche.contexte.enumeration.MethodeIdentification;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.OrigineEnjeu;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.SensInfluence;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.Tendance;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/** Un enjeu interne ou externe de l'organisme (ISO 9001 §4.1). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "enj_enjeu")
public class Enjeu extends AuditEntity {

    @Column(name = "reference", nullable = false, length = 20)
    private String reference;

    @Column(name = "intitule", nullable = false, length = 200)
    private String intitule;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 10)
    private TypeEnjeu type;

    @Column(name = "categorie_id")
    private UUID categorieId;

    @Column(name = "sous_categorie_id")
    private UUID sousCategorieId;

    @Enumerated(EnumType.STRING)
    @Column(name = "sens", length = 15)
    private SensInfluence sens;

    @Enumerated(EnumType.STRING)
    @Column(name = "methode_identification", nullable = false, length = 15)
    private MethodeIdentification methodeIdentification;

    @Enumerated(EnumType.STRING)
    @Column(name = "origine", length = 30)
    private OrigineEnjeu origine;

    @Column(name = "origine_precision")
    private String originePrecision;

    @Column(name = "date_identification", nullable = false)
    private LocalDate dateIdentification;

    @Enumerated(EnumType.STRING)
    @Column(name = "horizon", length = 10)
    private Horizon horizon;

    @Enumerated(EnumType.STRING)
    @Column(name = "tendance", length = 15)
    private Tendance tendance;

    /** L'enjeu découle-t-il des changements climatiques ? {@code null} tant que la question n'a pas de réponse. */
    @Column(name = "lie_climat")
    private Boolean lieClimat;

    @Column(name = "lie_climat_explication", columnDefinition = "text")
    private String lieClimatExplication;

    @Column(name = "confidentiel", nullable = false)
    private boolean confidentiel;

    @Column(name = "influence", columnDefinition = "text")
    private String influence;

    /** La dernière évaluation, recopiée ; toutes restent dans {@code enj_evaluation}. */
    @Enumerated(EnumType.STRING)
    @Column(name = "niveau_pertinence", length = 15)
    private NiveauPertinence niveauPertinence;

    @Column(name = "score", precision = 5, scale = 2)
    private BigDecimal score;

    @Column(name = "justification", columnDefinition = "text")
    private String justification;

    @Enumerated(EnumType.STRING)
    @Column(name = "priorite", length = 10)
    private Priorite priorite;

    /** Celui qui répond de l'enjeu : le titulaire du circuit. */
    @Column(name = "responsable_id")
    private String responsableId;

    @Column(name = "responsable_nom")
    private String responsableNom;

    /** Celui qui le surveille une fois validé. */
    @Column(name = "surveillant_id")
    private String surveillantId;

    @Column(name = "surveillant_nom")
    private String surveillantNom;

    @Column(name = "modalites_surveillance", columnDefinition = "text")
    private String modalitesSurveillance;

    @Column(name = "frequence_mois")
    private Integer frequenceMois;

    @Column(name = "date_derniere_revue")
    private LocalDate dateDerniereRevue;

    @Column(name = "date_prochaine_revue")
    private LocalDate dateProchaineRevue;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 25)
    private StatutEnjeu statut;

    @Column(name = "archive", nullable = false)
    private boolean archive;

    @Column(name = "motif_archivage", columnDefinition = "text")
    private String motifArchivage;

    /** Ce que la dernière revue, ou le dernier relevé, a constaté. */
    @Column(name = "evolution_constatee", columnDefinition = "text")
    private String evolutionConstatee;

    /** La revue en cours est devant le responsable qualité ou la direction : la fiche ne change plus. */
    @Column(name = "revue_soumise", nullable = false)
    private boolean revueSoumise;

    /** L'échéance de revue a déjà été reportée dans ce cycle (RG-ENJ-051). */
    @Column(name = "revue_reportee", nullable = false)
    private boolean revueReportee;

    /** L'échéance de revue déjà rappelée au responsable. */
    @Column(name = "rappel_de_revue")
    private LocalDate rappelDeRevue;

    /** Les faits déjà déclarés établis au moteur : seuls les changements lui sont dits. */
    @Column(name = "faits", length = 500)
    private String faits;

    @BatchSize(size = 50)
    @ElementCollection
    @CollectionTable(name = "enj_enjeu_entite", joinColumns = @JoinColumn(name = "enjeu_id"))
    private Set<StructureConcernee> entites = new LinkedHashSet<>();

    @BatchSize(size = 50)
    @ElementCollection
    @CollectionTable(name = "enj_enjeu_processus", joinColumns = @JoinColumn(name = "enjeu_id"))
    private Set<StructureConcernee> processus = new LinkedHashSet<>();

    /** Les orientations stratégiques et les résultats attendus auxquels l'enjeu se rattache. */
    @BatchSize(size = 50)
    @ElementCollection
    @CollectionTable(name = "enj_enjeu_repere", joinColumns = @JoinColumn(name = "enjeu_id"))
    @Column(name = "repere_id", nullable = false)
    private Set<UUID> reperes = new LinkedHashSet<>();

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** L'état des champs, pour le journal des modifications. */
    public Map<String, Object> releve() {
        Map<String, Object> releve = new LinkedHashMap<>();
        releve.put("intitule", intitule);
        releve.put("description", description);
        releve.put("type", type);
        releve.put("categorie", categorieId);
        releve.put("sousCategorie", sousCategorieId);
        releve.put("sens", sens);
        releve.put("origine", origine);
        releve.put("originePrecision", originePrecision);
        releve.put("dateIdentification", dateIdentification);
        releve.put("horizon", horizon);
        releve.put("tendance", tendance);
        releve.put("lieClimat", lieClimat);
        releve.put("lieClimatExplication", lieClimatExplication);
        releve.put("confidentiel", confidentiel);
        releve.put("influence", influence);
        releve.put("responsable", responsableNom);
        releve.put("surveillant", surveillantNom);
        releve.put("modalitesSurveillance", modalitesSurveillance);
        releve.put("frequenceMois", frequenceMois);
        releve.put("evolutionConstatee", evolutionConstatee);
        releve.put("entites", noms(entites));
        releve.put("processus", noms(processus));
        releve.put("reperes", new TreeSet<>(reperes));
        return releve;
    }

    private static String noms(Set<StructureConcernee> structures) {
        return structures.stream().map(StructureConcernee::libelle).filter(Objects::nonNull).sorted()
                .collect(Collectors.joining(", "));
    }
}
