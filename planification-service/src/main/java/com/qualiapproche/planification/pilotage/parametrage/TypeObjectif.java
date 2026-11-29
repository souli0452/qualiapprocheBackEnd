package com.qualiapproche.planification.pilotage.parametrage;

import com.qualiapproche.common.parametrage.ParametreBase;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/** Un type d'objectif : stratégique, opérationnel… Liste « Type » du formulaire objectif. */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "type_objectif")
public class TypeObjectif extends ParametreBase {
}
