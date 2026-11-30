package com.qualiapproche.common.parametrage;

import com.qualiapproche.common.dto.AuditEntityDto;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/** Une valeur de liste de choix, telle que l'écran la lit et la saisit : voir {@link ParametreBase}. */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@Schema(description = "Valeur d'une liste de choix paramétrable, propre à la direction.")
public class ParametreBaseDto extends AuditEntityDto {

    @Schema(description = "Code lu par le programme, unique dans la direction. Figé sur une valeur système.", example = "ATTEINT")
    private String code;

    @Schema(description = "Libellé affiché dans les listes.", example = "Atteint")
    private String libelle;

    @Schema(description = "Aide affichée à l'administrateur.")
    private String description;

    @Schema(description = "Rang dans la liste, du premier au dernier.", example = "1")
    private int ordre;

    @Schema(description = "Proposée dans les listes ; une valeur retirée reste lisible sur les dossiers qui la citent.")
    private boolean actif;

    @Schema(description = "Livrée avec le module et lue par les calculs : ni recodée, ni retirée.", accessMode = Schema.AccessMode.READ_ONLY)
    private boolean systeme;
}
