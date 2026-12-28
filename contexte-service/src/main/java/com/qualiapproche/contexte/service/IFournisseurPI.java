package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.dto.ExigencePIResumeDto;
import com.qualiapproche.contexte.dto.PartieInteresseeResumeDto;
import com.qualiapproche.contexte.enumeration.StatutPI;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IFournisseurPI {

    List<PartieInteresseeResumeDto> listerPartiesActives(UUID directionId);

    List<PartieInteresseeResumeDto> listerParStatut(UUID directionId, StatutPI statut);

    Optional<PartieInteresseeResumeDto> trouverParId(UUID id, UUID directionId);

    List<ExigencePIResumeDto> listerExigencesParPI(UUID partieInteresseeId, UUID directionId);

    long compterParStatut(UUID directionId, StatutPI statut);
}
