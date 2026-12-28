package com.qualiapproche.evaluation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Une rubrique ajoutée au rapport ; son rang est sa place dans la liste. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RubriqueRapportDto {
    @NotBlank(message = "Une rubrique du rapport porte un titre.")
    @Size(max = 255)
    private String titre;
    private String contenu;
}
