package com.qualiapproche.evaluation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/** Le compte rendu d'une transmission d'écarts au module Non-conformités. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransmissionDto {

    /**
     * Les écarts confiés au courtier : leur dossier s'ouvre dans les instants qui suivent, et le
     * numéro apparaît sur l'écart à la réponse du module Non-conformités.
     */
    private int transmis;

    /**
     * Toujours zéro : tout écart qui peut partir est confié au courtier d'un coup, sans plafond.
     * Gardé pour l'écran, qui relançait tant qu'il en restait.
     */
    private int restants;

    /** Les écarts qui n'ont pas pu partir, chacun avec sa raison : ils restent à transmettre. */
    @Builder.Default
    private List<String> echecs = new ArrayList<>();
}
