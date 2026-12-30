package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.dto.CoteDuRisque;
import com.qualiapproche.planification.enumeration.OptionTraitement;
import com.qualiapproche.planification.enumeration.SourceIdentification;
import com.qualiapproche.planification.enumeration.StatutRisque;
import com.qualiapproche.planification.enumeration.TypeCotation;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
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
 * <p>Les trois cotations sont recopiées de leur dernière {@link CotationRisque} — probabilité,
 * gravité, maîtrise et score — pour lire le registre sans parcourir l'historique, et projetées
 * quand les échelles changent ; le niveau, lui, se calcule à la lecture d'après les réglages.</p>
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

    /** La catégorie paramétrée (UC-05). */
    @Column(name = "categorie_id")
    private UUID categorieId;

    /** Son chemin complet, recopié pour l'affichage : « Fournisseurs › Sous-traitance ». */
    @Column(name = "categorie", length = 205)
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "perimetre_id")
    private Perimetre perimetre;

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

    /** Échéance du traitement en cours, fixée à son ouverture selon la criticité (réponse C8). */
    @Column(name = "date_echeance_traitement")
    private LocalDate dateEcheanceTraitement;

    /** Faits déclarés au moteur, pour n'envoyer que ceux qui changent. */
    @Column(name = "faits", length = 500)
    private String faits;

    /** Actions rattachées au risque, propositions comprises, annulées exclues. */
    @Builder.Default
    @Column(name = "plans_total", nullable = false)
    private int plansTotal = 0;

    /** Celles de ces actions qui sont soldées. */
    @Builder.Default
    @Column(name = "plans_soldes", nullable = false)
    private int plansSoldes = 0;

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

    @Column(name = "probabilite_brute")
    private Integer probabiliteBrute;

    @Column(name = "gravite_brute")
    private Integer graviteBrute;

    @Column(name = "probabilite_actuelle")
    private Integer probabiliteActuelle;

    @Column(name = "gravite_actuelle")
    private Integer graviteActuelle;

    /** Le rang du niveau de maîtrise des moyens existants, à la cotation actuelle. */
    @Column(name = "maitrise_actuelle")
    private Integer maitriseActuelle;

    @Column(name = "probabilite_cible")
    private Integer probabiliteCible;

    @Column(name = "gravite_cible")
    private Integer graviteCible;

    @Column(name = "maitrise_cible")
    private Integer maitriseCible;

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

    /** Note une cotation sur la fiche ; la brute est sans maîtrise : c'est le risque inhérent. */
    public void noter(TypeCotation type, int probabilite, int gravite, Integer maitrise, int score) {
        noterScore(type, score);
        if (type == TypeCotation.BRUTE) {
            probabiliteBrute = probabilite;
            graviteBrute = gravite;
        } else if (type == TypeCotation.ACTUELLE) {
            probabiliteActuelle = probabilite;
            graviteActuelle = gravite;
            maitriseActuelle = maitrise;
        } else {
            probabiliteCible = probabilite;
            graviteCible = gravite;
            maitriseCible = maitrise;
        }
    }

    /** La dernière cotation de ce type ; nulle s'il n'est pas coté. */
    public CoteDuRisque cote(TypeCotation type) {
        return switch (type) {
            case BRUTE -> scoreBrut == null ? null : new CoteDuRisque(probabiliteBrute, graviteBrute, null, scoreBrut);
            case ACTUELLE -> scoreActuel == null ? null
                    : new CoteDuRisque(probabiliteActuelle, graviteActuelle, maitriseActuelle, scoreActuel);
            default -> scoreCible == null ? null
                    : new CoteDuRisque(probabiliteCible, graviteCible, maitriseCible, scoreCible);
        };
    }

    /** La cotation qui compte : l'actuelle, ou la brute tant que l'actuelle n'est pas cotée. */
    public CoteDuRisque coteCourante() {
        return scoreActuel != null ? cote(TypeCotation.ACTUELLE) : cote(TypeCotation.BRUTE);
    }

    /** Le type de la cotation qui compte. */
    public TypeCotation typeCourant() {
        return scoreActuel != null ? TypeCotation.ACTUELLE : TypeCotation.BRUTE;
    }

    /** La criticité actuelle a-t-elle été cotée depuis l'ouverture de la réévaluation en cours ? */
    public boolean reevalue() {
        return reevaluationOuverteLe != null && actuelleCoteeLe != null && !actuelleCoteeLe.isBefore(reevaluationOuverteLe);
    }

    private static String axes(Integer probabilite, Integer gravite, Integer maitrise) {
        if (probabilite == null || gravite == null) {
            return null;
        }
        return "P" + probabilite + " × G" + gravite + (maitrise == null ? "" : " · maîtrise " + maitrise);
    }

    /** Ce que le journal compare d'une version à l'autre. */
    public Map<String, Object> releve() {
        Map<String, Object> releve = new LinkedHashMap<>();
        releve.put("intitule", intitule);
        releve.put("evenementRedoute", evenementRedoute);
        releve.put("processusId", processusId);
        releve.put("categorie", categorie);
        releve.put("categorieId", categorieId);
        releve.put("source", source);
        releve.put("responsableId", responsableId);
        releve.put("piloteId", piloteId);
        releve.put("activite", activite);
        releve.put("perimetreId", perimetre == null ? null : perimetre.getId());
        releve.put("perimetreLibelle", perimetre == null ? null : perimetre.getLibelle());
        releve.put("objectifsImpactes", objectifsImpactes);
        releve.put("optionTraitement", optionTraitement);
        releve.put("justificationTraitement", justificationTraitement);
        releve.put("causes", List.copyOf(causes));
        releve.put("consequences", List.copyOf(consequences));
        releve.put("scoreBrut", scoreBrut);
        releve.put("scoreActuel", scoreActuel);
        releve.put("scoreCible", scoreCible);
        releve.put("cotationBrute", axes(probabiliteBrute, graviteBrute, null));
        releve.put("cotationActuelle", axes(probabiliteActuelle, graviteActuelle, maitriseActuelle));
        releve.put("cotationCible", axes(probabiliteCible, graviteCible, maitriseCible));
        return releve;
    }
}
