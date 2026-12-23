package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.service.IFournisseurPI;

import java.util.List;

public record ImportPartiesSaisie(
        List<IFournisseurPI.PartieExterne> parties,
        List<IFournisseurPI.ExigenceExterne> exigences) {
}
