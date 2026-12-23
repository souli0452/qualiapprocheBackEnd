package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.Dimension;
import com.qualiapproche.contexte.enumeration.Horizon;
import com.qualiapproche.contexte.enumeration.SensInfluence;

public record FacteurSaisie(Dimension dimension, String libelle, String description, SensInfluence sens, Horizon horizon,
                            Integer niveau) {
}
