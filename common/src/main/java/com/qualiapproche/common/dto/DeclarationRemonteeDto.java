package com.qualiapproche.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.qualiapproche.common.enumeration.DecisionRemontee;
import com.qualiapproche.common.enumeration.NiveauPressenti;
import com.qualiapproche.common.enumeration.StatutRemontee;
import com.qualiapproche.common.enumeration.TypeRemontee;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

import static com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(NON_NULL)
@Schema(description = "Risque ou opportunité déclaré à la clôture d'une non-conformité, et retour de sa qualification.")
public class DeclarationRemonteeDto {
    @Schema(description = "Identifiant stable de la déclaration, à conserver lors d'une correction du brouillon.")
    private UUID id;
    private UUID nonConformiteId;
    private TypeRemontee type;
    private String intitule;
    @Schema(description = "Événement redouté pour un risque, bénéfice attendu pour une opportunité.")
    private String evenementRedouteOuBenefice;
    private String cause;
    @Schema(description = "Conséquence redoutée pour un risque, gain attendu pour une opportunité.")
    private String consequenceOuGain;
    private NiveauPressenti niveauPressenti;
    private UUID risqueExistantProcheId;
    private String risqueExistantProcheReference;
    private StatutRemontee statut;
    private DecisionRemontee decisionRetour;
    private UUID elementId;
    private String referenceRetour;
    private TypeRemontee typeRetenu;
    private String motifRetour;
    private LocalDateTime declareeLe;
    private LocalDateTime traiteeLe;
}
