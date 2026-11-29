package com.qualiapproche.planification.pilotage.maitrise;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Un onglet de la zone « Actions et maîtrise » : ses éléments, ou l'indisponibilité de son module,
 * qui n'empêche pas les autres onglets de s'afficher (UC-06, exception 1b).
 */
public record OngletDto<T>(
        @Schema(description = "Faux si le module d'origine n'a pas répondu, ou n'est pas ouvert à l'utilisateur.")
        boolean disponible,
        @Schema(example = "Données momentanément indisponibles") String message,
        @Schema(description = "Le compteur de l'onglet : les éléments en cours (non clos, non soldés).") int enCours,
        List<T> elements) {

    static <T> OngletDto<T> de(List<T> elements, int enCours) {
        return new OngletDto<>(true, null, enCours, elements);
    }

    static <T> OngletDto<T> indisponible(String message) {
        return new OngletDto<>(false, message, 0, List.of());
    }

    /** L'onglet d'un module qui n'existe pas encore (Risques et opportunités) : vide, sans erreur. */
    static <T> OngletDto<T> aVenir() {
        return new OngletDto<>(true, "Module à venir", 0, List.of());
    }
}
