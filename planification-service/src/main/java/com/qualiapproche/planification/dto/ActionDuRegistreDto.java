package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.TypeElementRO;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Une action d'un risque ou d'une opportunité, telle que l'écran la montre. */
public record ActionDuRegistreDto(UUID id, String numero, TypeElementRO typeDossier, UUID dossierId, String dossierReference,
                                  String dossierIntitule, String intitule, String description, UUID processusId,
                                  String processusLibelle, UUID responsableId, String responsableNom, LocalDate dateEcheance,
                                  LocalDate dateRealisation, String critereEfficacite, String constatEfficacite,
                                  ValeurDto statut, boolean enRetard, String motifAnnulation, List<PieceDto> pieces) {
}
