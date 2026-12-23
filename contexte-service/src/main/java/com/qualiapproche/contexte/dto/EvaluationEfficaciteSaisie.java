package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.ResultatEfficacite;

/** Ce que le responsable de l'enjeu a mesuré au critère du plan. */
public record EvaluationEfficaciteSaisie(ResultatEfficacite resultat, String valeurMesuree, String constat) {
}
