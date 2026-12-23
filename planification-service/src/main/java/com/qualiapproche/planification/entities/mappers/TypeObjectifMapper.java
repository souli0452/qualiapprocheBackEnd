package com.qualiapproche.planification.entities.mappers;

import com.qualiapproche.planification.dto.TypeObjectifDto;
import com.qualiapproche.planification.entities.TypeObjectif;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface TypeObjectifMapper {

    TypeObjectifDto toDto(TypeObjectif entite);
}
