package com.qualiapproche.referentiel.service;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.qualiapproche.common.dto.ExigenceDto;

public interface ExigenceService {
    ExigenceDto create(ExigenceDto departementDto);

    ExigenceDto getExigenceById(UUID id);

    Page<ExigenceDto> allExigences(String recherche, Pageable pageable);

    ExigenceDto update(ExigenceDto departementDto);

    void delete(UUID id);
}

