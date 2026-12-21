package com.qualiapproche.common.messagerie;

import com.qualiapproche.common.enumeration.NiveauPressenti;
import com.qualiapproche.common.enumeration.TypeRemontee;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RemonteeDeclaree {
    private UUID declarationId;
    private UUID nonConformiteId;
    private String numeroNc;
    private UUID directionId;
    private TypeRemontee type;
    private String intitule;
    private String evenementRedouteOuBenefice;
    private String cause;
    private String consequenceOuGain;
    private NiveauPressenti niveauPressenti;
    private UUID risqueExistantProcheId;
    private String risqueExistantProcheReference;
    private String declareParId;
    private String declareParNom;
    private Instant declareeLe;
}
