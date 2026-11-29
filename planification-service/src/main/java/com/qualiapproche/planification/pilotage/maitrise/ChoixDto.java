package com.qualiapproche.planification.pilotage.maitrise;

import java.util.UUID;

/** Une valeur d'une liste du module Non-conformités (type, gravité), pour le formulaire pré-rempli. */
public record ChoixDto(UUID id, String libelle, String couleur) {
}
