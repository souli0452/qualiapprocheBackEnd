package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.ConfigurationPIP;

import java.util.UUID;

public record ConfigurationPIPDto(
        UUID id,
        int seuilPertinente,
        int seuilAReexaminer,
        int freqHauteMois,
        int freqStandardMois,
        int freqNonPertinenteMois,
        int delaiRelanceJours,
        UUID responsablePipId,
        String responsablePipNom,
        boolean activationsConflit,
        Long seuilBudget,
        String observations) {

    public static ConfigurationPIPDto de(ConfigurationPIP c) {
        return new ConfigurationPIPDto(
                c.getId(), c.getSeuilPertinente(), c.getSeuilAReexaminer(),
                c.getFreqHauteMois(), c.getFreqStandardMois(), c.getFreqNonPertinenteMois(),
                c.getDelaiRelanceJours(), c.getResponsablePipId(), c.getResponsablePipNom(),
                c.isActivationsConflit(), c.getSeuilBudget(), c.getObservations());
    }
}
