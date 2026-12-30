package com.qualiapproche.referentiel.service;

import com.qualiapproche.common.dto.FormationDto;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface FormationService {
    FormationDto create(FormationDto formationDto);
    FormationDto update(FormationDto formationDto);
    FormationDto getById(UUID id);
    Page<FormationDto> getAll(String recherche, Pageable pageable);

    FormationDto delete(UUID id);
}
