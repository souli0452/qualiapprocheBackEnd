package com.qualiapproche.contexte.pip.integration;

import com.qualiapproche.contexte.pip.dto.ExigencePIResumeDto;
import com.qualiapproche.contexte.pip.dto.PartieInteresseeResumeDto;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.repository.ExigencePIRepository;
import com.qualiapproche.contexte.pip.repository.PartieInteresseeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class FournisseurPI implements IFournisseurPI {

    private final PartieInteresseeRepository piRepo;
    private final ExigencePIRepository exiRepo;

    public FournisseurPI(PartieInteresseeRepository piRepo, ExigencePIRepository exiRepo) {
        this.piRepo = piRepo;
        this.exiRepo = exiRepo;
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
    public List<PartieInteresseeResumeDto> listerParStatut(UUID directionId, StatutPI statut) {
        return piRepo.findByDirectionIdAndStatut(directionId, statut)
                .stream()
                .map(PartieInteresseeResumeDto::de)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PartieInteresseeResumeDto> trouverParId(UUID id, UUID directionId) {
        return piRepo.findById(id)
                .filter(pi -> directionId.equals(pi.getDirectionId()))
                .map(PartieInteresseeResumeDto::de);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExigencePIResumeDto> listerExigencesParPI(UUID partieInteresseeId, UUID directionId) {
        return exiRepo.findByPartieInteresseeIdAndDirectionId(partieInteresseeId, directionId)
                .stream()
                .map(ExigencePIResumeDto::de)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public long compterParStatut(UUID directionId, StatutPI statut) {
        return piRepo.countByDirectionIdAndStatut(directionId, statut);
    }
}
