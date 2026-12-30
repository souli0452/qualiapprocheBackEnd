package com.qualiapproche.referentiel.service;

import com.qualiapproche.common.dto.CategorieFichierDto;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CategorieFichierService {
    CategorieFichierDto create(CategorieFichierDto categorieFichierDto);

    CategorieFichierDto update(CategorieFichierDto categorieFichierDto);

    Page<CategorieFichierDto> allCategorieFichier(String recherche, Pageable pageable);

    CategorieFichierDto getCategorieFichierById(UUID id);
}
