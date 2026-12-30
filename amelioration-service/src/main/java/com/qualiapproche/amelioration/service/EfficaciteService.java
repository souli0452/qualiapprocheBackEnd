package com.qualiapproche.amelioration.service;

import com.qualiapproche.common.dto.EfficaciteDto;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface EfficaciteService {
    EfficaciteDto create(EfficaciteDto efficaciteDto);
    EfficaciteDto update(EfficaciteDto efficaciteDto);
    EfficaciteDto getById(UUID id);
    Page<EfficaciteDto> getAll(Pageable pageable);

    void delete(UUID id);
}
