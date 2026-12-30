package com.qualiapproche.amelioration.service.impl;

import com.qualiapproche.common.dto.EfficaciteDto;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.amelioration.entities.Efficacite;
import com.qualiapproche.amelioration.entities.mappers.EfficaciteMapper;
import com.qualiapproche.amelioration.repository.EfficaciteRepository;
import com.qualiapproche.amelioration.repository.EfficaciteSpecification;
import com.qualiapproche.amelioration.service.EfficaciteService;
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
public class EfficaciteServiceImpl implements EfficaciteService {

    private final EfficaciteMapper efficaciteMapper;
    private final EfficaciteRepository efficaciteRepository;


    @Override
    @Transactional
    public EfficaciteDto create(EfficaciteDto efficaciteDto) {
        Efficacite efficacite = efficaciteMapper.toEntity(efficaciteDto);
        efficacite = efficaciteRepository.save(efficacite);
        return efficaciteMapper.toDto((efficacite));
    }

    @Override
    public EfficaciteDto getById(UUID id) {
        if (efficaciteRepository.existsById(id)) {
            return efficaciteMapper.toDto(efficaciteRepository.getReferenceById(id));
        } else {
            throw new ResponseStatusException(HttpStatus.OK, "Ce Efficacite n'existe pas.");
        }
    }

    /** Le référentiel paginé en base, sans filtre ; tri par date de création descendante par défaut. */
    @Override
    @Transactional(readOnly = true)
    public Page<EfficaciteDto> getAll(Pageable pageable) {
        Page<Efficacite> page = efficaciteRepository.findAll(EfficaciteSpecification.toutes(),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES));
        return page.map(efficaciteMapper::toDto);
    }

    /** Les champs sur lesquels le tri se laisse demander ; les autres se replient sur la date de création descendante. */
    private static final Set<String> CHAMPS_TRIABLES = Set.of("libelle", "description", "createdAt");

    @Override
    @Transactional
    public EfficaciteDto update(EfficaciteDto efficaciteDto) {
        return efficaciteRepository.findById(efficaciteDto.getId()).map(efficaciteExisted -> {
            efficaciteMapper.updateEntityFromDto(efficaciteDto, efficaciteExisted);
            efficaciteExisted = efficaciteRepository.save(efficaciteExisted);
            return efficaciteMapper.toDto((efficaciteExisted));
        }).orElseThrow(() -> new ResponseStatusException(HttpStatus.NO_CONTENT, "Aucun département trouvé."));
    }

    @Override
    public void delete(UUID id) {
        Efficacite efficacite = efficaciteRepository.getReferenceById(id);
        // La base refuse désormais de supprimer ce qu'une non-conformité désigne encore (V7) :
        // on le dit, plutôt que de laisser le refus sortir en erreur interne au commit.
        try {
            efficaciteRepository.delete(efficacite);
            efficaciteRepository.flush();
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ce niveau d'efficacité est encore employé(e) par des non-conformités : il ne peut pas être supprimé.");
        }
    }
}
