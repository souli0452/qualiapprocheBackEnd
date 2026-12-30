package com.qualiapproche.referentiel.service.impl;

import com.qualiapproche.common.dto.DepartementDto;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.referentiel.entities.Departement;
import com.qualiapproche.referentiel.entities.mappers.DepartementMapper;
import com.qualiapproche.referentiel.repository.DepartementRepository;
import com.qualiapproche.referentiel.repository.DepartementSpecification;
import com.qualiapproche.referentiel.service.DepartementService;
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
public class DepartementServiceImpl implements DepartementService {

    /** Le tri ne survit que sur ces champs ; les autres se replient sur la date de création descendante. */
    private static final Set<String> CHAMPS_TRIABLES = Set.of(
            "libelleDepartement", "descriptionDepartement", "createdAt", "updateAt");

    private final DepartementMapper departementMapper;
    private final DepartementRepository departementRepository;
    @Override
    public DepartementDto create(DepartementDto departementDto) {
        Departement departement = departementMapper.toEntity(departementDto);
        return departementMapper.toDto(departementRepository.save(departement));
    }

    @Override
    public DepartementDto getDepartementById(UUID id) {
        if (departementRepository.existsById(id)) {
            return departementMapper.toDto(departementRepository.getReferenceById(id));
        } else {
            throw new ResponseStatusException(HttpStatus.OK, "Ce departement n'existe pas.");
        }
    }

    @Override
    public Page<DepartementDto> getallDepartement(String recherche, Pageable pageable) {
        return departementRepository.findAll(DepartementSpecification.de(recherche),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES))
                .map(departementMapper::toDto);
    }

    @Override
    public DepartementDto update(DepartementDto departementDto) {
        return departementRepository.findById(departementDto.getId()).map(departementExisted -> {
            departementMapper.updateEntityFromDto(departementDto, departementExisted);
            return departementMapper.toDto(departementRepository.save(departementExisted));
        }).orElseThrow(() -> new ResponseStatusException(HttpStatus.NO_CONTENT, "Aucun département trouvé."));
    }

    @Override
    public void delete(UUID id) {
        Departement departement = departementRepository.getReferenceById(id);
        departementRepository.delete(departement);
    }
}
