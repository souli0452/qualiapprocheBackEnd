package com.qualiapproche.amelioration.service.impl;

import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.qualiapproche.common.dto.ActionDto;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.amelioration.entities.Action;
import com.qualiapproche.amelioration.entities.mappers.ActionMapper;
import com.qualiapproche.amelioration.repository.ActionRepository;
import com.qualiapproche.amelioration.repository.ActionSpecification;
import com.qualiapproche.amelioration.service.ActionService;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ActionServiceImpl implements ActionService {

    private final ActionMapper actionMapper;
    private final ActionRepository actionRepository;


    @Override
    @Transactional
    public ActionDto create(ActionDto actionDto) {
        Action action = actionMapper.toEntity(actionDto);
        action = actionRepository.save(action);
        return actionMapper.toDto((action));
    }

    @Override
    public ActionDto getById(UUID id) {
        if (actionRepository.existsById(id)) {
            return actionMapper.toDto(actionRepository.getReferenceById(id));
        } else {
            throw new ResponseStatusException(HttpStatus.OK, "Ce Action n'existe pas.");
        }
    }

    /** Le référentiel paginé en base, sans filtre ; tri par date de création descendante par défaut. */
    @Override
    @Transactional(readOnly = true)
    public Page<ActionDto> getAll(Pageable pageable) {
        Page<Action> page = actionRepository.findAll(ActionSpecification.toutes(),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES));
        return page.map(actionMapper::toDto);
    }

    /** Les champs sur lesquels le tri se laisse demander ; les autres se replient sur la date de création descendante. */
    private static final Set<String> CHAMPS_TRIABLES = Set.of("libelle", "description", "createdAt");

    @Override
    @Transactional
    public ActionDto update(ActionDto actionDto) {
        return actionRepository.findById(actionDto.getId()).map(ActionExisted -> {
            actionMapper.updateEntityFromDto(actionDto, ActionExisted);
            ActionExisted = actionRepository.save(ActionExisted);
            return actionMapper.toDto((ActionExisted));
        }).orElseThrow(() -> new ResponseStatusException(HttpStatus.NO_CONTENT, "Aucun action trouvée."));
    }

    @Override
    public void delete(UUID id) {
        Action action = actionRepository.getReferenceById(id);
        // La base refuse désormais de supprimer ce qu'une non-conformité désigne encore (V7) :
        // on le dit, plutôt que de laisser le refus sortir en erreur interne au commit.
        try {
            actionRepository.delete(action);
            actionRepository.flush();
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cette action est encore employé(e) par des non-conformités : il ne peut pas être supprimé.");
        }
    }
}
