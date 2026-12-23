package com.qualiapproche.contexte.dto;

import java.util.List;

/** Tout le registre validé d'une direction. Une enveloppe et non une liste nue, que la réponse découperait en pages. */
public record EnjeuxPublies(List<EnjeuPublie> enjeux) {
}
