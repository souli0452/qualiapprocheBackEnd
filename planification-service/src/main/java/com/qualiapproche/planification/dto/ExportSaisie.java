package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.ModeleRapport;
import com.qualiapproche.storage.RenduDocument;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/** La fenêtre « Exporter le tableau de bord » : période, contenu, format. */
@Schema(description = "Demande d'export du tableau de bord pour la période affichée.")
public record ExportSaisie(
        @Schema(description = "Exercice ; vide, celui du tableau de bord par défaut.") UUID exerciceId,
        @Schema(description = "Clé de la période de suivi affichée ; vide, celle par défaut.", example = "MOIS:2026-10-01") String fenetre,
        @Schema(description = "COMPLET, SYNTHESE ou INDICATEURS.") ModeleRapport modele,
        @Schema(description = "PDF ou WORD.") RenduDocument.Format format) {
}
