package com.qualiapproche.referentiel.service.impl;

import com.qualiapproche.common.dto.ReglementationDto;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.referentiel.entities.Reglementation;
import com.qualiapproche.referentiel.entities.mappers.ReglementationMapper;
import com.qualiapproche.referentiel.repository.ReglementationRepository;
import com.qualiapproche.referentiel.repository.ReglementationSpecification;
import com.qualiapproche.referentiel.service.ReglementationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReglementationServiceImpl implements ReglementationService {

    /** Le tri ne survit que sur ces champs ; les autres se replient sur la date de création descendante. */
    private static final Set<String> CHAMPS_TRIABLES = Set.of(
            "nomReglementation", "descriptionReglementation", "organismeReglementation",
            "createdAt", "updateAt");

    private final ReglementationRepository reglementationRepository;
    private final ReglementationMapper reglementationMapper;

    @Override
    public ReglementationDto create(ReglementationDto reglementationDto) {
        Reglementation reglementation = reglementationMapper.toEntity(reglementationDto);
        return reglementationMapper.toDto(reglementationRepository.save(reglementation));
    }

    @Override
    public ReglementationDto update(ReglementationDto reglementationDto) {
        return reglementationRepository.findById(reglementationDto.getId()).map(reglementationExisted -> {
            reglementationMapper.updateEntityFromDto(reglementationDto, reglementationExisted);
            return reglementationMapper.toDto(reglementationRepository.save(reglementationExisted));
        }).orElseThrow(() -> new ResponseStatusException(HttpStatus.OK, "Aucune réglementation trouvée."));
    }

    @Override
    public Page<ReglementationDto> allReglementations(String recherche, Pageable pageable) {
        return reglementationRepository.findAll(ReglementationSpecification.de(recherche),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES))
                .map(reglementationMapper::toDto);
    }

    @Override
    public ReglementationDto getReglementationById(UUID id) {
        if (reglementationRepository.existsById(id)) {
            return reglementationMapper.toDto(reglementationRepository.getReferenceById(id));
        } else {
            throw new ResponseStatusException(HttpStatus.OK, "Cette reglementation n'existe pas.");
        }
    }

    @Override
    public void delete(UUID id) {
        if (reglementationRepository.existsById(id)) {
            reglementationRepository.deleteById(id);
        } else {
            throw new ResponseStatusException(HttpStatus.OK, "Cette reglementation n'existe pas.");
        }
    }
}

