package com.qualiapproche.referentiel.service.impl;

import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.qualiapproche.common.dto.ExigenceDto;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.referentiel.entities.Exigence;
import com.qualiapproche.referentiel.entities.mappers.ExigenceMapper;
import com.qualiapproche.referentiel.repository.ExigenceRepository;
import com.qualiapproche.referentiel.repository.ExigenceSpecification;
import com.qualiapproche.referentiel.service.ExigenceService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ExigenceServiceImpl implements ExigenceService {

    /** Le tri ne survit que sur ces champs ; les autres se replient sur la date de création descendante. */
    private static final Set<String> CHAMPS_TRIABLES = Set.of(
            "libelleExigence", "descriptionExigence", "dateEcheanceExigence", "statut",
            "createdAt", "updateAt");

    private final ExigenceRepository exigenceRepository;
    private final ExigenceMapper exigenceMapper;

    @Override
    public ExigenceDto create(ExigenceDto exigenceDto) {
        Exigence exigence = exigenceMapper.toEntity(exigenceDto);
        return exigenceMapper.toDto(exigenceRepository.save(exigence));
    }

    @Override
    public ExigenceDto update(ExigenceDto exigenceDto) {
        return exigenceRepository.findById(exigenceDto.getId()).map(exigenceExisted -> {
            exigenceMapper.updateEntityFromDto(exigenceDto, exigenceExisted);
            return exigenceMapper.toDto(exigenceRepository.save(exigenceExisted));
        }).orElseThrow(() -> new ResponseStatusException(HttpStatus.OK, "Aucune Exigence trouvée."));
    }

    @Override
    public Page<ExigenceDto> allExigences(String recherche, Pageable pageable) {
        return exigenceRepository.findAll(ExigenceSpecification.de(recherche),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES))
                .map(exigenceMapper::toDto);
    }

    @Override
    public ExigenceDto getExigenceById(UUID id) {
        if (exigenceRepository.existsById(id)) {
            return exigenceMapper.toDto(exigenceRepository.getReferenceById(id));
        } else {
            throw new ResponseStatusException(HttpStatus.OK, "Cette exigence n'existe pas.");
        }
    }

    @Override
    public void delete(UUID id) {
        if (exigenceRepository.existsById(id)) {
            exigenceRepository.deleteById(id);
        } else {
            throw new ResponseStatusException(HttpStatus.OK, "Cette exigence n'existe pas.");
        }
    }
}
