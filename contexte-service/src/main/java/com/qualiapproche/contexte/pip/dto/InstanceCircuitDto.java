package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.InstanceCircuitPI;
import com.qualiapproche.contexte.pip.enumeration.TypeCircuitPI;

import java.time.LocalDateTime;
import java.util.UUID;

public record InstanceCircuitDto(
        UUID id,
        UUID partieInteresseeId,
        TypeCircuitPI typeCircuit,
        UUID workflowInstanceId,
        String etapeCourante,
        String etapeCouranteLibelle,
        LocalDateTime dateOuverture,
        LocalDateTime dateCloture,
        String statut,
        String observations,
        LocalDateTime createdAt) {

    public static InstanceCircuitDto de(InstanceCircuitPI i) {
        return new InstanceCircuitDto(
                i.getId(), i.getPartieInteresseeId(), i.getTypeCircuit(), i.getWorkflowInstanceId(),
                i.getEtapeCourante(), i.getEtapeCouranteLibelle(), i.getDateOuverture(),
                i.getDateCloture(), i.getStatut(), i.getObservations(), i.getCreatedAt());
    }
}
