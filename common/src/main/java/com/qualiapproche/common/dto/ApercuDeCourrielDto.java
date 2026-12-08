package com.qualiapproche.common.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Un courriel rendu avec des valeurs d'exemple, pour l'aperçu de l'écran des modèles.
 *
 * @param sujet objet, variables substituées
 * @param html  corps HTML, logo compris : à afficher dans un cadre isolé ({@code iframe sandbox})
 * @param texte version texte brut
 */
@Schema(description = "Aperçu d'un modèle de courriel, rendu avec des valeurs d'exemple.")
public record ApercuDeCourrielDto(String sujet, String html, String texte) {
}
