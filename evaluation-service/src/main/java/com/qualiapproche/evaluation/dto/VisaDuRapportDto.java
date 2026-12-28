package com.qualiapproche.evaluation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** Une décision prise sur le rapport. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VisaDuRapportDto {
    private String etape;
    private boolean favorable;
    private String auteurId;
    private String auteurNom;
    private String commentaire;
    private LocalDateTime viseLe;
}
