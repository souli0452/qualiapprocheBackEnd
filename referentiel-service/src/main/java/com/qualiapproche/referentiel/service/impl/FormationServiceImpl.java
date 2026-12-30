package com.qualiapproche.referentiel.service.impl;

import com.qualiapproche.common.dto.FormationDto;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.referentiel.entities.Formation;
import com.qualiapproche.referentiel.entities.mappers.FormationMapper;
import com.qualiapproche.referentiel.repository.FormationRepository;
import com.qualiapproche.referentiel.repository.FormationSpecification;
import com.qualiapproche.referentiel.service.FormationService;
import com.qualiapproche.common.utils.StatutEnum;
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
public class FormationServiceImpl implements FormationService {

    /** Le tri ne survit que sur ces champs ; les autres se replient sur la date de création descendante. */
    private static final Set<String> CHAMPS_TRIABLES = Set.of(
            "libelleFormation", "descriptionFormation", "statut", "createdAt", "updateAt");

    private final FormationRepository formationRepository;
    private final FormationMapper formationMapper;
    @Override
    public FormationDto create(FormationDto formationDto) {
        Formation formation = formationMapper.toEntity(formationDto);
        formation.setStatut(StatutEnum.ACTIF);
        return formationMapper.toDto(formationRepository.save(formation));
    }

    @Override
    public FormationDto update(FormationDto formationDto) {
        return formationRepository.findById(formationDto.getId()).map(formation -> {
            formationMapper.updateEntityFromDto(formationDto, formation);
            return formationMapper.toDto(formationRepository.save(formation));
        }).orElseThrow(() -> new ResponseStatusException(HttpStatus.OK, "Aucune formation trouvée."));
    }

    @Override
    public FormationDto getById(UUID id) {
        return formationMapper.toDto(formationRepository.getReferenceById(id));
    }

    @Override
    public Page<FormationDto> getAll(String recherche, Pageable pageable) {
        return formationRepository.findAll(FormationSpecification.de(recherche),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES))
                .map(formationMapper::toDto);
    }

    @Override
    public FormationDto delete(UUID id) {
        Formation formation = formationRepository.getReferenceById(id);
        formation.setStatut(StatutEnum.INACTIF);
        return formationMapper.toDto(formationRepository.save(formation));
    }
}
