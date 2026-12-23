package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Tendance;

import java.util.Map;

/** Des notes à coter sans rien enregistrer ; la décision et la tendance éclairent la priorité proposée. */
public record SimulationSaisie(Map<String, Integer> notes, NiveauPertinence decision, Tendance tendance) {
}
