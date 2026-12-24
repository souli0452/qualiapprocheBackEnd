package com.qualiapproche.contexte.pip.integration;

import com.qualiapproche.contexte.pip.registre.PartieInteresseeResumeDto;

import java.util.List;
import java.util.UUID;

public interface IFournisseurPI {
    List<PartieInteresseeResumeDto> listerPartiesActives(UUID directionId);
    PartieInteresseeResumeDto trouverParId(UUID id, UUID directionId);
}
