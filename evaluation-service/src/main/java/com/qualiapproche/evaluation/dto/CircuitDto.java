package com.qualiapproche.evaluation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

/** Un circuit de validation, réduit à ce que l'audit en montre et en ouvre. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CircuitDto {
    private UUID id;
    private String nom;
    private List<EtapeDuCircuitDto> steps;
}
