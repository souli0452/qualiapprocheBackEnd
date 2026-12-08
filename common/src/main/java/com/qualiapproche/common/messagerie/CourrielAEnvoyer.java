package com.qualiapproche.common.messagerie;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Un courriel à remettre, sous l'une de deux formes :
 * <ul>
 *   <li>{@link #corps} — déjà rendu par le service qui l'émet, envoyé tel quel ;</li>
 *   <li>{@link #contenu} — le contenu seul, que workflow-service met en page dans le gabarit
 *       maître QualiSira.</li>
 * </ul>
 *
 * <p>Les deux coexistent le temps que chaque service migre vers le gabarit maître. Les champs
 * inconnus sont ignorés : un consommateur plus ancien que l'émetteur lit encore le message.</p>
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourrielAEnvoyer {
    private String destinataire;
    private String copie;
    private String sujet;
    /** Corps HTML déjà rendu ; vide quand le courriel porte un {@link #contenu}. */
    private String corps;
    /** Contenu à mettre en page dans le gabarit maître ; prioritaire sur {@link #corps}. */
    private EmailTemplatePayload contenu;
    /** Version du contrat de {@link #contenu} ({@link EmailTemplatePayload#VERSION}) à l'émission. */
    private Integer versionContenu;
    /** D'où vient le courriel (« publication-constats », « relance-plan »…) : pour le diagnostic. */
    private String origine;
}
