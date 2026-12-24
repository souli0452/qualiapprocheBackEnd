package com.qualiapproche.contexte.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Le tableau de bord d'un pilote : les indicateurs IND-ENJ-11 à 14 et 19, sur ses processus et ce dont il répond. */
public record TableauPiloteDto(List<EnjeuResumeDto> enjeux, List<EnjeuResumeDto> aMettreAJour, List<EnjeuResumeDto> revuesProches,
                               boolean risquesDisponibles, List<LienDto> risquesEtOpportunites, List<RepartitionDto> actionsParStatut,
                               long actionsEnRetard, List<ActionDto> actionsOuvertes) {

    public record LienDto(String enjeuReference, ElementLieDto element) {
    }

    public record ActionDto(UUID id, UUID enjeuId, String enjeuReference, String numero, String intitule, String responsableNom,
                            LocalDate dateEcheance, String statut, boolean enRetard) {
    }
}
