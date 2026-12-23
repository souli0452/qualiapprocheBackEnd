package com.qualiapproche.planification.entities.mappers;

import com.qualiapproche.planification.dto.TypeAlerteDto;
import com.qualiapproche.planification.entities.TypeAlerte;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface TypeAlerteMapper {

    TypeAlerteDto toDto(TypeAlerte entite);
}
