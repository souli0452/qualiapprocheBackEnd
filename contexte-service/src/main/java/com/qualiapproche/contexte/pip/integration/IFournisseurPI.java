package com.qualiapproche.contexte.pip.integration;

import com.qualiapproche.contexte.pip.dto.ExigencePIResumeDto;
import com.qualiapproche.contexte.pip.dto.PartieInteresseeResumeDto;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;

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
