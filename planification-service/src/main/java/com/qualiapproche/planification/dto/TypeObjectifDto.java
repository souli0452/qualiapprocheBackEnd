package com.qualiapproche.planification.dto;

import com.qualiapproche.common.parametrage.ParametreBaseDto;
import com.qualiapproche.planification.entities.TypeObjectif;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/** Voir {@link TypeObjectif}. */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@Schema(description = "Un type d'objectif : stratégique, opérationnel… Liste « Type » du formulaire objectif.")
public class TypeObjectifDto extends ParametreBaseDto {
}
