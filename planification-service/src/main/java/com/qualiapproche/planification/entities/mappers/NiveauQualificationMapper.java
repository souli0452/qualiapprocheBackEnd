package com.qualiapproche.planification.entities.mappers;

import com.qualiapproche.planification.dto.NiveauQualificationDto;
import com.qualiapproche.planification.entities.NiveauQualification;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface NiveauQualificationMapper {

    NiveauQualificationDto toDto(NiveauQualification entite);
}
