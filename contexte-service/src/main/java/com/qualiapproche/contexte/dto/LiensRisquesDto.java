package com.qualiapproche.contexte.dto;

import java.util.List;

/** @param disponible faux si le module Risques ne répond pas : la liste est alors vide, sans que rien n'ait été délié */
public record LiensRisquesDto(boolean disponible, String message, List<ElementLieDto> elements) {
}
