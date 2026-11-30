package com.qualiapproche.planification.pilotage.processus;

import com.qualiapproche.common.dto.DestinataireDto;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.UUID;

/** Le bandeau Z1 : qui pilote le processus. */
@Schema(description = "Pilotes et copilotes d'un processus : les porteurs de ces rôles dans sa structure.")
public record EquipeDuProcessusDto(
        UUID processusId,
        List<DestinataireDto> pilotes,
        List<DestinataireDto> copilotes) {
}
