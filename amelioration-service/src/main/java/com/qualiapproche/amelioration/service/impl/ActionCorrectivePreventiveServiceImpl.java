package com.qualiapproche.amelioration.service.impl;

import com.qualiapproche.common.dto.ActionCorrectivePreventiveDto;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.amelioration.entities.ActionCorrectivePreventive;
import com.qualiapproche.amelioration.entities.ActionExisgence;
import com.qualiapproche.amelioration.entities.mappers.ActionCorrectivePreventiveMapper;
import com.qualiapproche.amelioration.repository.ActionCorrectivePreventiveRepository;
import com.qualiapproche.amelioration.repository.ActionCorrectivePreventiveSpecification;
import com.qualiapproche.amelioration.repository.ActionExigenceRepository;
import com.qualiapproche.amelioration.service.ActionCorrectivePreventiveService;
import com.qualiapproche.common.utils.StatutEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ActionCorrectivePreventiveServiceImpl implements ActionCorrectivePreventiveService {
    private final ActionCorrectivePreventiveRepository repository;
    private final ActionCorrectivePreventiveMapper actionMapper;
    private final ActionExigenceRepository actionExigenceRepository;

    @Override
    @Transactional
    public ActionCorrectivePreventiveDto createAction(ActionCorrectivePreventiveDto actionCorrectivePreventiveDto) {
        ActionCorrectivePreventive actionCorrectivePreventive = actionMapper.toEntity(actionCorrectivePreventiveDto);
        actionCorrectivePreventive.setStatut(StatutEnum.ACTIF);

        // On sauvegarde l'action d'abord pour avoir son ID
        ActionCorrectivePreventive savedAction = repository.save(actionCorrectivePreventive);

        if (actionCorrectivePreventiveDto.getExigences() != null && !actionCorrectivePreventiveDto.getExigences().isEmpty()) {
            actionCorrectivePreventiveDto.getExigences().forEach(exigence -> {
                ActionExisgence actionexigence = new ActionExisgence();
                actionexigence.setAction(savedAction);
                actionexigence.setExigenceId(exigence.getId());
                actionExigenceRepository.save(actionexigence);
            });
        }
        return actionMapper.toDto(savedAction);
    }

    @Override
    @Transactional
    public ActionCorrectivePreventiveDto updateAction(ActionCorrectivePreventiveDto actionCorrectivePreventiveDto) {
        ActionCorrectivePreventive actionCorrectivePreventive = repository.getReferenceById(actionCorrectivePreventiveDto.getId());
        if (Objects.nonNull(actionCorrectivePreventive)) {
            actionMapper.updateEntityFromDto(actionCorrectivePreventiveDto, actionCorrectivePreventive);
            actionCorrectivePreventive = repository.save(actionCorrectivePreventive);
            if (actionCorrectivePreventiveDto.getExigences() != null && !actionCorrectivePreventiveDto.getExigences().isEmpty()) {
                deleteActionExigence(actionCorrectivePreventive.getId());
                ActionCorrectivePreventive finalActionCorrectivePreventive1 = actionCorrectivePreventive;
                actionCorrectivePreventiveDto.getExigences().forEach(exigence -> {
                    ActionExisgence actionexigence = new ActionExisgence();
                    actionexigence.setAction(finalActionCorrectivePreventive1);
                    actionexigence.setExigenceId(exigence.getId());
                    actionExigenceRepository.save(actionexigence);
                });
            }
        }
        return actionMapper.toDto(actionCorrectivePreventive);
    }

    @Override
    public ActionCorrectivePreventiveDto getActionById(UUID id) {
        return actionMapper.toDto(repository.getReferenceById(id));
    }

    /** Le registre paginé en base, sans filtre ; tri par date de création descendante par défaut. */
    @Override
    @Transactional(readOnly = true)
    public Page<ActionCorrectivePreventiveDto> getAlls(Pageable pageable) {
        Page<ActionCorrectivePreventive> page = repository.findAll(ActionCorrectivePreventiveSpecification.toutes(),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES));
        return page.map(actionMapper::toDto);
    }

    /** Les champs sur lesquels le tri se laisse demander ; les autres se replient sur la date de création descendante. */
    private static final Set<String> CHAMPS_TRIABLES =
            Set.of("libelle", "responsable", "statut", "type", "dateDebut", "dateFin", "createdAt");

    @Override
    @Transactional
    public ActionCorrectivePreventiveDto deleteAction(UUID id) {
        ActionCorrectivePreventive actionCorrectivePreventive = repository.getReferenceById(id);
        actionCorrectivePreventive.setStatut(StatutEnum.INACTIF);
        actionCorrectivePreventive = repository.save(actionCorrectivePreventive);
        return actionMapper.toDto(actionCorrectivePreventive);
    }

    public void deleteActionExigence(UUID id) {
        List<ActionExisgence> exisgences = actionExigenceRepository.findActionExisgenceByAction_Id(id);
        exisgences.forEach(actionExisgence -> {
            actionExigenceRepository.deleteById(actionExisgence.getId());
        });

    }
}
