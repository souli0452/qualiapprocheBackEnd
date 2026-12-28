package com.qualiapproche.evaluation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/** Un processus de l'appelant, réduit à ce que l'audit en lit. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessusPiloteDto {
    private UUID id;
    /** PILOTE, COPILOTE ou CONSULTATION. */
    private String monRole;
}
