package com.qualiapproche.common.messagerie.courriel;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Une ligne clé / valeur du récapitulatif (« Processus », « Référence »…). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EmailMetaItem(String label, String value) {
}
