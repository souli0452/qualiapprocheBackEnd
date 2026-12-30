package com.qualiapproche.amelioration.service;

import com.qualiapproche.common.dto.ReclamationDto;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ReclamationService {

    ReclamationDto create(ReclamationDto reclamationDto);
    ReclamationDto update(ReclamationDto reclamationDto);
    Page<ReclamationDto> allReclamations(Pageable pageable);
    ReclamationDto getReclamationById(UUID id);

    void delete(UUID id);
}
