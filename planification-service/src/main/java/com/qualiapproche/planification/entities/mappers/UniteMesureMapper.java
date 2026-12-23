package com.qualiapproche.planification.entities.mappers;

import com.qualiapproche.planification.dto.UniteMesureDto;
import com.qualiapproche.planification.entities.UniteMesure;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface UniteMesureMapper {

    UniteMesureDto toDto(UniteMesure entite);
}
