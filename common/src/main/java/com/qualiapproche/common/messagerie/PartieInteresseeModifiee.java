package com.qualiapproche.common.messagerie;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * Une fiche de partie intéressée a été créée, modifiée, évaluée ou archivée.
 * Le message ne transporte que l'identité ; le consommateur relit la fiche si
 * le détail lui est nécessaire.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PartieInteresseeModifiee {
    private UUID partieInteresseeId;
    private UUID directionId;
    private String denomination;
    private String statut;
}
