package com.qualiapproche.amelioration.service;
import com.qualiapproche.common.dto.ActionDto;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ActionService {
    ActionDto create(ActionDto actionDto);
    ActionDto update(ActionDto actionDto);
    ActionDto getById(UUID id);
    Page<ActionDto> getAll(Pageable pageable);
    void delete(UUID id);
}
