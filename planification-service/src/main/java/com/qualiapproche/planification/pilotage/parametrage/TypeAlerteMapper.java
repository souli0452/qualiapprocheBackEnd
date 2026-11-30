package com.qualiapproche.planification.pilotage.parametrage;

import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface TypeAlerteMapper {

    TypeAlerteDto toDto(TypeAlerte entite);
}
