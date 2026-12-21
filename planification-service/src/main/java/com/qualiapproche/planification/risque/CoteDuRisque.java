package com.qualiapproche.planification.risque;

/**
 * La dernière cotation d'un type, telle que la fiche la garde : sur les échelles en vigueur, car
 * elle est projetée à chaque changement d'échelle. Probabilité et gravité manquent seulement pour
 * une fiche cotée avant leur enregistrement : le niveau se lit alors sur le score.
 */
public record CoteDuRisque(Integer probabilite, Integer gravite, Integer maitrise, int score) {
}
