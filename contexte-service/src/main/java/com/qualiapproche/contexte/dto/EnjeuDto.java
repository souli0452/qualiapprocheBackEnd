package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.StructureConcernee;
import com.qualiapproche.contexte.enumeration.Horizon;
import com.qualiapproche.contexte.enumeration.MethodeIdentification;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.OrigineEnjeu;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.SensInfluence;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.Tendance;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * La fiche complète.
 *
 * @param manquantsSoumission  ce qu'il reste à remplir avant de soumettre (RG-ENJ-010)
 * @param manquantsValidation  ce qu'il reste avant de proposer à la validation (RG-ENJ-011)
 * @param casDArbitrage        pourquoi la direction aura à trancher ; vide, elle ne sera pas saisie (RG-ENJ-046)
 * @param revue                la revue en cours, avec ce qu'il lui manque ; {@code null} hors d'une revue
 * @param derniereEvaluation   avec son motif d'écart, que le valideur doit voir (RG-ENJ-023)
 */
public record EnjeuDto(
        UUID id,
        @Schema(description = "Attribuée par le module.", example = "ENJ-2026-001")
        String reference,
        String intitule,
        String description,
        TypeEnjeu type,
        CategorieDto categorie,
        CategorieDto sousCategorie,
        SensInfluence sens,
        MethodeIdentification methodeIdentification,
        OrigineEnjeu origine,
        String originePrecision,
        LocalDate dateIdentification,
        Horizon horizon,
        Tendance tendance,
        Boolean lieClimat,
        String lieClimatExplication,
        boolean confidentiel,
        String influence,
        List<StructureConcernee> entites,
        List<StructureConcernee> processus,
        List<RepereDto> reperes,
        NiveauPertinence niveauPertinence,
        BigDecimal score,
        String justification,
        Priorite priorite,
        String responsableId,
        String responsableNom,
        String surveillantId,
        String surveillantNom,
        String modalitesSurveillance,
        Integer frequenceMois,
        LocalDate dateDerniereRevue,
        LocalDate dateProchaineRevue,
        @Schema(description = "L'échéance de revue est passée et la revue n'est pas validée.")
        boolean revueEnRetard,
        @Schema(description = "L'état publié par le circuit : il ne s'écrit pas d'ici.")
        StatutEnjeu statut,
        @Schema(description = "À afficher tel quel.")
        String statutLibelle,
        boolean archive,
        String motifArchivage,
        String createurId,
        String createurNom,
        LocalDateTime creeLe,
        @Schema(description = "Ce qui manque pour soumettre, prêt à afficher ; vide, la fiche est prête.")
        List<String> manquantsSoumission,
        @Schema(description = "Ce qui manque pour proposer à la validation, plan compris.")
        List<String> manquantsValidation,
        @Schema(description = "Les raisons qui mèneront l'enjeu devant la direction ; vide, elle n'est pas saisie.")
        List<String> casDArbitrage,
        EvaluationDto derniereEvaluation,
        @Schema(description = "L'appelant peut modifier la fiche maintenant.")
        boolean modifiable,
        @Schema(description = "L'appelant peut évaluer la pertinence maintenant.")
        boolean evaluable,
        @Schema(description = "L'appelant peut archiver l'enjeu.")
        boolean archivable,
        @Schema(description = "Brouillon sans lien, que l'appelant peut supprimer.")
        boolean supprimable,
        String evolutionConstatee,
        @Schema(description = "La revue en cours, ou rien.")
        RevueDto revue,
        @Schema(description = "La revue peut encore être reportée par l'appelant.")
        boolean revueReportable,
        @Schema(description = "L'appelant peut réactiver cet enjeu archivé.")
        boolean reactivable,
        @Schema(description = "Avertissement à montrer au valideur qui est aussi créateur ou responsable ; sinon nul.")
        String signalement) {
}
