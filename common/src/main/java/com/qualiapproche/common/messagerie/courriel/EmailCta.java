package com.qualiapproche.common.messagerie.courriel;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Le bouton d'action unique du courriel. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EmailCta(String label, String url) {
}
