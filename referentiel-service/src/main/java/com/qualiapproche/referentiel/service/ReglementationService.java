package com.qualiapproche.referentiel.service;

import com.qualiapproche.common.dto.ReglementationDto;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ReglementationService {
    ReglementationDto create(ReglementationDto reglementationDto);
    ReglementationDto update(ReglementationDto reglementationDto);
    Page<ReglementationDto> allReglementations(String recherche, Pageable pageable);
    ReglementationDto getReglementationById(UUID id);

    void delete(UUID id);
}
