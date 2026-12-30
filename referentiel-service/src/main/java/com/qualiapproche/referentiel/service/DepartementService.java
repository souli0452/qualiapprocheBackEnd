package com.qualiapproche.referentiel.service;

import com.qualiapproche.common.dto.DepartementDto;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface DepartementService {
    DepartementDto create(DepartementDto departementDto);

    DepartementDto getDepartementById(UUID id);

    Page<DepartementDto> getallDepartement(String recherche, Pageable pageable);

    DepartementDto update(DepartementDto departementDto);

    void delete(UUID id);
}
