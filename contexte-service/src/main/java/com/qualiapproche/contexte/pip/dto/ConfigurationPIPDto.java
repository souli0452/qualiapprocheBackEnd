package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.ConfigurationPIP;

import java.util.UUID;

public record ConfigurationPIPDto(
        UUID id,
        int seuilPertinence,
        int periodiciteRevueMois,
        int delaiRelanceJours,
        UUID responsablePipId,
        String responsablePipNom,
        boolean activationsConflit,
        String observations) {

    public static ConfigurationPIPDto de(ConfigurationPIP c) {
        return new ConfigurationPIPDto(
                c.getId(), c.getSeuilPertinence(), c.getPeriodiciteRevueMois(),
                c.getDelaiRelanceJours(), c.getResponsablePipId(), c.getResponsablePipNom(),
                c.isActivationsConflit(), c.getObservations());
    }
}
