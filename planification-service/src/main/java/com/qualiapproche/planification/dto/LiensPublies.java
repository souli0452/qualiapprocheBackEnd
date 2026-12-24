package com.qualiapproche.planification.dto;

import java.util.List;

/** Une enveloppe et non une liste nue, que la réponse découperait en pages. */
public record LiensPublies(List<LienPublie> liens) {
}
