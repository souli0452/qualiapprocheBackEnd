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
 * @param derniereEvaluation   avec son motif d'écart, que le valideur doit voir (RG-ENJ-023)
 */
public record EnjeuDto(UUID id, String reference, String intitule, String description, TypeEnjeu type, CategorieDto categorie,
                       CategorieDto sousCategorie, SensInfluence sens, MethodeIdentification methodeIdentification,
                       OrigineEnjeu origine, String originePrecision, LocalDate dateIdentification, Horizon horizon,
                       Tendance tendance, Boolean lieClimat, String lieClimatExplication, boolean confidentiel, String influence,
                       List<StructureConcernee> entites, List<StructureConcernee> processus, List<RepereDto> reperes,
                       NiveauPertinence niveauPertinence, BigDecimal score, String justification, Priorite priorite,
                       String responsableId, String responsableNom, String surveillantId, String surveillantNom,
                       String modalitesSurveillance, Integer frequenceMois, LocalDate dateDerniereRevue,
                       LocalDate dateProchaineRevue, boolean revueEnRetard, StatutEnjeu statut, String statutLibelle,
                       boolean archive, String motifArchivage, String createurId, String createurNom, LocalDateTime creeLe,
                       List<String> manquantsSoumission, List<String> manquantsValidation, List<String> casDArbitrage,
                       EvaluationDto derniereEvaluation, boolean modifiable, boolean evaluable, boolean archivable,
                       boolean supprimable) {
}
