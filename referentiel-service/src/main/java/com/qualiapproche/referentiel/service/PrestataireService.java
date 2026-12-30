package com.qualiapproche.referentiel.service;

import com.qualiapproche.common.dto.PrestataireDto;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface PrestataireService {

    PrestataireDto create(PrestataireDto prestataireDto);
    PrestataireDto update(PrestataireDto prestataireDto);
    Page<PrestataireDto> allPrestataires(String recherche, Pageable pageable);
    PrestataireDto getPrestataireById(UUID id);

    void delete(UUID id);
}

