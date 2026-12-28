package com.qualiapproche.evaluation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Une étape de validation, telle que l'administrateur l'a réglée : qui s'en charge, et dans quel ordre. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EtapeDuCircuitDto {
    private String code;
    private String nomEtape;
    private int stepOrder;
    /** Le rôle qui décide à cette étape. */
    private String responsableRole;
    private String description;
    private String emailTemplateCode;
}
