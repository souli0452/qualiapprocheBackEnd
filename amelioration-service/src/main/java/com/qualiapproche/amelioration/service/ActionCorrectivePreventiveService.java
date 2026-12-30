package com.qualiapproche.amelioration.service;

import com.qualiapproche.common.dto.ActionCorrectivePreventiveDto;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ActionCorrectivePreventiveService {
    ActionCorrectivePreventiveDto createAction(ActionCorrectivePreventiveDto actionCorrectivePreventiveDto);
    ActionCorrectivePreventiveDto updateAction(ActionCorrectivePreventiveDto actionCorrectivePreventiveDto);
    ActionCorrectivePreventiveDto getActionById(UUID id);
    Page<ActionCorrectivePreventiveDto> getAlls(Pageable pageable);
    ActionCorrectivePreventiveDto deleteAction(UUID id);

}
