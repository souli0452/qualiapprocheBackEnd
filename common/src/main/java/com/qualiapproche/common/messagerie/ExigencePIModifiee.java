package com.qualiapproche.common.messagerie;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * Une exigence d'une partie intéressée a changé de statut (CREATION ou DECISION).
 * Le message ne transporte que l'identité ; le consommateur relit l'exigence si
 * le détail lui est nécessaire.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExigencePIModifiee {
    private UUID exigenceId;
    private UUID partieInteresseeId;
    private UUID directionId;
    private String reference;
    private String statut;
}
