package com.qualiapproche.planification.entities.mappers;

import com.qualiapproche.planification.dto.NiveauAlerteDto;
import com.qualiapproche.planification.entities.NiveauAlerte;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface NiveauAlerteMapper {

    NiveauAlerteDto toDto(NiveauAlerte entite);
}
