package com.qualiapproche.planification.lien;

import java.util.List;

public record ImportPartiesSaisie(
        List<IFournisseurPI.PartieExterne> parties,
        List<IFournisseurPI.ExigenceExterne> exigences) {
}
