package com.qualiapproche.contexte.pip.integration;

import com.qualiapproche.contexte.pip.dto.PartieInteresseeResumeDto;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class FournisseurPI implements IFournisseurPI {

    private final PartieInteresseeRepository piRepo;

    public FournisseurPI(PartieInteresseeRepository piRepo) {
        this.piRepo = piRepo;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PartieInteresseeResumeDto> listerPartiesActives(UUID directionId) {
        return piRepo.findByDirectionIdAndStatut(directionId, StatutPI.PERTINENTE)
                .stream()
                .map(PartieInteresseeResumeDto::de)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public PartieInteresseeResumeDto trouverParId(UUID id, UUID directionId) {
        return piRepo.findById(id)
                .filter(pi -> directionId.equals(pi.getDirectionId()))
                .map(PartieInteresseeResumeDto::de)
                .orElse(null);
    }
}
