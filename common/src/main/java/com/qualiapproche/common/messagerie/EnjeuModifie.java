package com.qualiapproche.common.messagerie;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * Un enjeu du registre validé a changé — décision, archivage. Le message ne dit que lequel : le
 * module qui le cite relit le registre, si bien qu'un message relivré ou attardé ne rétablit
 * jamais un ancien état.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnjeuModifie {
    private UUID enjeuId;
    private UUID directionId;
}
