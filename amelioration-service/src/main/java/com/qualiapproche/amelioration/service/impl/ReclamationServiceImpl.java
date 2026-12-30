package com.qualiapproche.amelioration.service.impl;

import com.qualiapproche.common.dto.ReclamationDto;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.amelioration.entities.Reclamation;
import com.qualiapproche.amelioration.entities.mappers.ReclamationMapper;
import com.qualiapproche.amelioration.repository.ReclamationRepository;
import com.qualiapproche.amelioration.repository.ReclamationSpecification;
import com.qualiapproche.amelioration.service.ReclamationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReclamationServiceImpl implements ReclamationService {

    private final ReclamationRepository reclamationRepository;
    private final ReclamationMapper reclamationMapper;

    @Override
    @Transactional
    public ReclamationDto create(ReclamationDto reclamationDto) {
        Reclamation reclamation = reclamationMapper.toEntity(reclamationDto);
        reclamation = reclamationRepository.save(reclamation);
        return reclamationMapper.toDto((reclamation));
    }

    @Override
    @Transactional
    public ReclamationDto update(ReclamationDto reclamationDto) {
        return reclamationRepository.findById(reclamationDto.getId()).map(reclamationExisted -> {
            reclamationMapper.updateEntityFromDto(reclamationDto, reclamationExisted);
            reclamationExisted = reclamationRepository.save(reclamationExisted);
            return reclamationMapper.toDto((reclamationExisted));
        }).orElseThrow(() -> new ResponseStatusException(HttpStatus.OK, "Aucune reclamation trouvée."));
    }

    /** Le registre paginé en base, sans filtre ; tri par date de création descendante par défaut. */
    @Override
    @Transactional(readOnly = true)
    public Page<ReclamationDto> allReclamations(Pageable pageable) {
        Page<Reclamation> page = reclamationRepository.findAll(ReclamationSpecification.toutes(),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES));
        return page.map(reclamationMapper::toDto);
    }

    /** Les champs sur lesquels le tri se laisse demander ; les autres se replient sur la date de création descendante. */
    private static final Set<String> CHAMPS_TRIABLES =
            Set.of("numeroReference", "nomDemendeur", "dateReclamation", "createdAt");

    @Override
    public ReclamationDto getReclamationById(UUID id) {
        if (reclamationRepository.existsById(id)) {
            return reclamationMapper.toDto(reclamationRepository.getReferenceById(id));
        } else {
            throw new ResponseStatusException(HttpStatus.OK, "Cette reclamation n'existe pas.");
        }
    }

    @Override
    public void delete(UUID id) {
        if (reclamationRepository.existsById(id)) {
            reclamationRepository.deleteById(id);
        } else {
            throw new ResponseStatusException(HttpStatus.OK, "Cette reclamation n'existe pas.");
        }
    }
}
