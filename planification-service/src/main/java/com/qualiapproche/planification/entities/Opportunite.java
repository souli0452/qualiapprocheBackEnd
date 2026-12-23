package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.enumeration.PrioriteOpportunite;
import com.qualiapproche.planification.enumeration.StatutOpportunite;
import com.qualiapproche.planification.enumeration.StrategieOpportunite;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** La fiche d'une opportunité, ses valeurs courantes et l'avancement de sa concrétisation. */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "opportunite")
public class Opportunite extends AuditEntity {

    @Column(name = "reference", nullable = false, length = 20)
    private String reference;

    @Column(name = "intitule", nullable = false)
    private String intitule;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "processus_id", nullable = false)
    private UUID processusId;

    @Column(name = "processus_libelle")
    private String processusLibelle;

    /** La catégorie paramétrée (UC-05) ; facultative pour une opportunité. */
    @Column(name = "categorie_id")
    private UUID categorieId;

    /** Son chemin complet, recopié pour l'affichage. */
    @Column(name = "categorie", length = 205)
    private String categorie;

    /** Le porteur est le @TITULAIRE des étapes Évaluation et Concrétisation. */
    @Column(name = "porteur_id")
    private String porteurId;

    @Column(name = "porteur_nom")
    private String porteurNom;

    @Column(name = "responsable_id")
    private String responsableId;

    @Column(name = "responsable_nom")
    private String responsableNom;

    @Column(name = "benefice_attendu", columnDefinition = "text")
    private String beneficeAttendu;

    @Column(name = "indicateur")
    private String indicateur;

    @Column(name = "unite", length = 50)
    private String unite;

    @Column(name = "valeur_base", precision = 19, scale = 4)
    private BigDecimal valeurBase;

    @Column(name = "valeur_cible", precision = 19, scale = 4)
    private BigDecimal valeurCible;

    @Column(name = "valeur_actuelle", precision = 19, scale = 4)
    private BigDecimal valeurActuelle;

    @Column(name = "derniere_mesure_le")
    private LocalDate derniereMesureLe;

    @Builder.Default
    @Column(name = "benefices_mesures", nullable = false)
    private boolean beneficesMesures = false;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 30)
    private StatutOpportunite statut = StatutOpportunite.BROUILLON;

    @Enumerated(EnumType.STRING)
    @Column(name = "strategie", length = 20)
    private StrategieOpportunite strategie;

    @Column(name = "date_reexamen")
    private LocalDate dateReexamen;

    @Column(name = "motif_abandon", columnDefinition = "text")
    private String motifAbandon;

    @Column(name = "score")
    private Integer score;

    @Enumerated(EnumType.STRING)
    @Column(name = "priorite", length = 20)
    private PrioriteOpportunite priorite;

    @Builder.Default
    @ElementCollection
    @CollectionTable(name = "opportunite_risque", joinColumns = @JoinColumn(name = "opportunite_id"))
    @Column(name = "risque_id", nullable = false)
    private Set<UUID> risquesIds = new LinkedHashSet<>();

    @Builder.Default
    @Column(name = "plans_total", nullable = false)
    private int plansTotal = 0;

    @Builder.Default
    @Column(name = "plans_soldes", nullable = false)
    private int plansSoldes = 0;

    @Column(name = "faits", length = 500)
    private String faits;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    public boolean plansSoldes() {
        return plansTotal > 0 && plansSoldes >= plansTotal;
    }

    public Map<String, Object> releve() {
        Map<String, Object> releve = new LinkedHashMap<>();
        releve.put("intitule", intitule);
        releve.put("description", description);
        releve.put("processusId", processusId);
        releve.put("porteurId", porteurId);
        releve.put("responsableId", responsableId);
        releve.put("beneficeAttendu", beneficeAttendu);
        releve.put("indicateur", indicateur);
        releve.put("unite", unite);
        releve.put("valeurBase", valeurBase);
        releve.put("valeurCible", valeurCible);
        releve.put("valeurActuelle", valeurActuelle);
        releve.put("risquesIds", List.copyOf(risquesIds));
        releve.put("categorie", categorie);
        releve.put("strategie", strategie);
        releve.put("dateReexamen", dateReexamen);
        releve.put("motifAbandon", motifAbandon);
        releve.put("score", score);
        releve.put("priorite", priorite);
        return releve;
    }
}
