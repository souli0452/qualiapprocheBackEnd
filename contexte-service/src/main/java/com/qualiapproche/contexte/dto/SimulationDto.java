package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.ResultatPropose;

import java.math.BigDecimal;

public record SimulationDto(int version, BigDecimal score, ResultatPropose resultatPropose, Priorite prioriteProposee) {
}
