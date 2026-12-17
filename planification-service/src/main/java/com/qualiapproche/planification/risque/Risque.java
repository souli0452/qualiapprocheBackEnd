package com.qualiapproche.planification.risque;

import com.qualiapproche.common.base.AuditEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * La fiche d'un risque du registre.
 *
 * <p>Les autres modules n'y sont que des identifiants accompagnés de leur libellé recopié, sans
 * clé étrangère (réponse C2) : le processus est une structure SERVICE du référentiel, le
 * responsable et le pilote des utilisateurs Keycloak.</p>
 *
 * <p>Les scores des trois cotations sont recopiés de leur dernière {@link CotationRisque} pour
 * lire le registre sans parcourir l'historique ; le niveau, lui, se calcule à la lecture d'après
 * les seuils des réglages.</p>
 */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "risque")
public class Risque extends AuditEntity {

    /** R-AAAA-NNN, attribuée à la création (réponse n° 24). */
    @Column(name = "reference", nullable = false, length = 20)
    private String reference;

    @Column(name = "intitule", nullable = false)
    private String intitule;

    /** Ce qui peut arriver : l'ancienne « description » (réponse n° 16). */
    @Column(name = "evenement_redoute", columnDefinition = "text")
    private String evenementRedoute;

    @Column(name = "processus_id", nullable = false)
    private UUID processusId;

    @Column(name = "processus_libelle")
    private String processusLibelle;

    @Column(name = "categorie", length = 100)
    private String categorie;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", length = 30)
    private SourceIdentification source;

    /** Le responsable du risque : le @TITULAIRE du circuit (réponse n° 11). */
    @Column(name = "responsable_id")
    private String responsableId;

    @Column(name = "responsable_nom")
    private String responsableNom;

    /** Le pilote du processus, proposé à la création et modifiable (réponse C7). */
    @Column(name = "pilote_id")
    private String piloteId;

    @Column(name = "pilote_nom")
    private String piloteNom;

    @Column(name = "activite")
    private String activite;

    @Column(name = "perimetre")
    private String perimetre;

    @Column(name = "objectifs_impactes", columnDefinition = "text")
    private String objectifsImpactes;

    @Builder.Default
    @ElementCollection
    @CollectionTable(name = "risque_cause", joinColumns = @JoinColumn(name = "risque_id"))
    @OrderColumn(name = "ordre")
    @Column(name = "libelle", nullable = false, length = 500)
    private List<String> causes = new ArrayList<>();

    @Builder.Default
    @ElementCollection
    @CollectionTable(name = "risque_consequence", joinColumns = @JoinColumn(name = "risque_id"))
    @OrderColumn(name = "ordre")
    @Column(name = "libelle", nullable = false, length = 500)
    private List<String> consequences = new ArrayList<>();

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 30)
    private StatutRisque statut = StatutRisque.BROUILLON;

    @Enumerated(EnumType.STRING)
    @Column(name = "option_traitement", length = 20)
    private OptionTraitement optionTraitement;

    /** Obligatoire pour un risque accepté : il n'a pas de plan de traitement (réponse n° 5). */
    @Column(name = "justification_traitement", columnDefinition = "text")
    private String justificationTraitement;

    /** Indicateur « archivé » : l'archivage n'est pas un statut. */
    @Builder.Default
    @Column(name = "archive", nullable = false)
    private boolean archive = false;

    /** Prochaine revue d'un risque sous surveillance (réponse n° 7) ; vide sinon. */
    @Column(name = "date_prochaine_revue")
    private LocalDate dateProchaineRevue;

    /** Faits déclarés au moteur, pour n'envoyer que ceux qui changent. */
    @Column(name = "faits", length = 500)
    private String faits;

    /** Plans d'action rattachés au risque, propositions comprises (relevé d'amelioration-service). */
    @Builder.Default
    @Column(name = "plans_total", nullable = false)
    private int plansTotal = 0;

    /** Ceux de ces plans qui sont soldés. */
    @Builder.Default
    @Column(name = "plans_soldes", nullable = false)
    private int plansSoldes = 0;

    /** L'instant du dernier relevé appliqué : un relevé plus ancien, livré en retard, est écarté. */
    @Column(name = "plans_releves_le")
    private java.time.Instant plansRelevesLe;

    /**
     * L'ouverture de la dernière étape de réévaluation : une revue ne se conclut que sur une
     * criticité actuelle cotée depuis (réponse C10).
     */
    @Column(name = "reevaluation_ouverte_le")
    private java.time.Instant reevaluationOuverteLe;

    /** La dernière cotation de la criticité actuelle. */
    @Column(name = "actuelle_cotee_le")
    private java.time.Instant actuelleCoteeLe;

    @Column(name = "score_brut")
    private Integer scoreBrut;

    @Column(name = "score_actuel")
    private Integer scoreActuel;

    @Column(name = "score_cible")
    private Integer scoreCible;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** La criticité qui compte : l'actuelle, ou la brute tant que l'actuelle n'est pas cotée. */
    public Integer scoreCourant() {
        return scoreActuel != null ? scoreActuel : scoreBrut;
    }

    public void noterScore(TypeCotation type, int score) {
        if (type == TypeCotation.BRUTE) {
            scoreBrut = score;
        } else if (type == TypeCotation.ACTUELLE) {
            scoreActuel = score;
        } else {
            scoreCible = score;
        }
    }

    /** La criticité actuelle a-t-elle été cotée depuis l'ouverture de la réévaluation en cours ? */
    public boolean reevalue() {
        return reevaluationOuverteLe != null && actuelleCoteeLe != null && !actuelleCoteeLe.isBefore(reevaluationOuverteLe);
    }

    /** Ce que le journal compare d'une version à l'autre. */
    public Map<String, Object> releve() {
        Map<String, Object> releve = new LinkedHashMap<>();
        releve.put("intitule", intitule);
        releve.put("evenementRedoute", evenementRedoute);
        releve.put("processusId", processusId);
        releve.put("categorie", categorie);
        releve.put("source", source);
        releve.put("responsableId", responsableId);
        releve.put("piloteId", piloteId);
        releve.put("activite", activite);
        releve.put("perimetre", perimetre);
        releve.put("objectifsImpactes", objectifsImpactes);
        releve.put("optionTraitement", optionTraitement);
        releve.put("justificationTraitement", justificationTraitement);
        releve.put("causes", List.copyOf(causes));
        releve.put("consequences", List.copyOf(consequences));
        releve.put("scoreBrut", scoreBrut);
        releve.put("scoreActuel", scoreActuel);
        releve.put("scoreCible", scoreCible);
        return releve;
    }
}
