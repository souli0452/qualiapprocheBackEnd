package com.qualiapproche.evaluation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.qualiapproche.evaluation.enumeration.NiveauRisque;
import com.qualiapproche.evaluation.enumeration.OrigineDocument;
import com.qualiapproche.evaluation.enumeration.StatutAudit;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import static com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL;

/** Un audit tel que l'écran le lit et le saisit. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(NON_NULL)
public class AuditDto {
    private UUID id;
    private String reference;
    private String objectifsAudit;
    private String porteeAudit;
    private String criteresAudit;
    private LocalDate dateDebutPrevue;
    private LocalDate dateFinPrevue;
    private Integer dureeEstimeeJours;
    /** Lecture seule : posée au démarrage. */
    private LocalDate dateDebutReelle;
    private NiveauRisque niveauRisque;
    private String descriptionRisque;
    private StatutAudit statut;
    /** Calculé : dates dépassées, quel que soit le statut (voir {@code Audit.estEnRetard}). */
    private boolean enRetard;
    /** Jours de retard sur la date qui compte : début si pas démarré, fin si en cours. Nul à l'heure. */
    private Long joursDeRetard;
    /** Score de maturité RQAP-BF de l'audit : sa dernière évaluation validée, à défaut la dernière. */
    private Double scoreMaturite;
    private OrigineDocument origineRapport;
    private boolean rapportCharge;
    private String nomFichierRapport;
    private String referenceRapport;

    /** En lecture : vrai dès qu'un visa est posé ; constats et rapport restent verrouillés jusqu'à ce que le circuit soit reposé. */
    private boolean rapportEnSignature;
    /** Lecture seule : le programme annuel et le rapport global qui portent l'audit. */
    private UUID programmeId;
    private UUID rapportGlobalId;
    private String conclusionsRapport;
    private String recommandationsRapport;
    /** Lecture seule ici : elles se rédigent avec les conclusions du rapport. */
    private List<RubriqueRapportDto> rubriquesRapport;
    /** Pour un audit externe : l'organisme qui le mène. */
    private String organismeExterne;
    /** « ISO 9001 », « Grille RQAP-BF »... */
    private List<String> referentiels;
    /** Les domaines RQAP-BF concernés : des racines de l'arbre du référentiel. */
    private List<UUID> domaineRqapbfIds;
    private UUID typeAuditId;
    private String typeAuditLibelle;
    private boolean circuitExterne;
    /** Le processus audité : une structure de referentiel-service. */
    private UUID processusId;
    private List<UUID> siteIds;
    private UUID responsableEquipeId;
    private List<UUID> membreEquipeIds;
    /**
     * L'utilisateur connecté fait-il partie de l'équipe (responsable ou auditeur associé) ?
     * Calculé pour lui à chaque lecture, jamais saisi : l'écran s'en sert pour n'offrir les gestes
     * d'équipe qu'à ceux que le serveur laissera faire.
     */
    private boolean jeSuisDeLEquipe;
    private List<UUID> checklistIds;
    @Valid
    private List<ActionMaitriseRisqueDto> actionsMaitriseRisques;
    /** À la saisie : pourquoi l'audit est modifié. Retenu dans son historique, facultatif. */
    private String motifModification;
    /** En réponse à une création, une modification ou une validation : ce qui passe mais gênera plus tard. */
    private List<String> avertissements;
}
