package com.qualiapproche.planification.risque.reglages;

import java.util.UUID;

/**
 * Le paramétrage d'une direction vient de changer : les cotations des fiches doivent être
 * projetées sur les nouvelles échelles et reclassées (UC-03, postcondition). Publié dans la
 * transaction de la modification ; écouté de façon synchrone par le registre.
 *
 * @param echelleProbabilite la taille de l'échelle de probabilité avant le changement
 * @param echelleGravite     la taille de l'échelle de gravité avant le changement
 * @param niveauxMaitrise    le nombre de niveaux de maîtrise avant le changement
 */
public record ReglagesRisquesModifies(UUID directionId, int echelleProbabilite, int echelleGravite,
                                      int niveauxMaitrise) {
}
