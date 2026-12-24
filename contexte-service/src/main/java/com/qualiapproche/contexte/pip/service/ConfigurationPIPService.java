package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.pip.dto.ConfigurationPIPDto;
import com.qualiapproche.contexte.pip.dto.ConfigurationPIPSaisie;
import com.qualiapproche.contexte.pip.dto.CriterePertinenceDto;
import com.qualiapproche.contexte.pip.dto.CriterePertinenceSaisie;
import com.qualiapproche.contexte.pip.entities.ConfigurationPIP;
import com.qualiapproche.contexte.pip.entities.CriterePertinence;
import com.qualiapproche.contexte.pip.repository.ConfigurationPIPRepository;
import com.qualiapproche.contexte.pip.repository.CriterePertinenceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ConfigurationPIPService {

    private final ConfigurationPIPRepository configRepo;
    private final CriterePertinenceRepository critereRepo;
    private final CritereParDefaut critereParDefaut;

    public ConfigurationPIPService(ConfigurationPIPRepository configRepo,
                                   CriterePertinenceRepository critereRepo,
                                   CritereParDefaut critereParDefaut) {
        this.configRepo = configRepo;
        this.critereRepo = critereRepo;
        this.critereParDefaut = critereParDefaut;
    }

    @Transactional(readOnly = true)
    public ConfigurationPIPDto lire() {
        UUID dir = DirectionCourante.exiger();
        return configRepo.findByDirectionId(dir)
                .map(ConfigurationPIPDto::de)
                .orElseThrow(() -> new BusinessException("Configuration PIP non initialisée", HttpStatus.NOT_FOUND));
    }

    @Transactional
    public ConfigurationPIPDto enregistrer(ConfigurationPIPSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        ConfigurationPIP config = configRepo.findByDirectionId(dir)
                .orElseGet(() -> ConfigurationPIP.builder()
                        .seuilPertinence(50)
                        .periodiciteRevueMois(12)
                        .delaiRelanceJours(30)
                        .activationsConflit(false)
                        .build());
        config.setSeuilPertinence(saisie.seuilPertinence());
        config.setPeriodiciteRevueMois(saisie.periodiciteRevueMois());
        config.setDelaiRelanceJours(saisie.delaiRelanceJours());
        config.setResponsablePipId(saisie.responsablePipId());
        config.setResponsablePipNom(saisie.responsablePipNom());
        config.setActivationsConflit(saisie.activationsConflit());
        config.setObservations(saisie.observations());
        return ConfigurationPIPDto.de(configRepo.save(config));
    }

    @Transactional
    public void initialiser() {
        UUID dir = DirectionCourante.exiger();
        if (configRepo.findByDirectionId(dir).isEmpty()) {
            ConfigurationPIP config = ConfigurationPIP.builder()
                    .seuilPertinence(50)
                    .periodiciteRevueMois(12)
                    .delaiRelanceJours(30)
                    .activationsConflit(false)
                    .build();
            configRepo.save(config);
        }
        critereParDefaut.initialiserPourDirection(dir);
    }

    @Transactional(readOnly = true)
    public List<CriterePertinenceDto> listerCriteres() {
        UUID dir = DirectionCourante.exiger();
        return critereRepo.findByDirectionIdOrderByOrdre(dir).stream()
                .map(CriterePertinenceDto::de)
                .collect(Collectors.toList());
    }

    @Transactional
    public CriterePertinenceDto enregistrerCritere(CriterePertinenceSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        CriterePertinence c = critereRepo.findByCodeAndDirectionId(saisie.code(), dir)
                .orElseGet(CriterePertinence::new);
        c.setCode(saisie.code());
        c.setLibelle(saisie.libelle());
        c.setDescription(saisie.description());
        c.setPoids(saisie.poids());
        c.setActif(saisie.actif());
        c.setOrdre(saisie.ordre());
        return CriterePertinenceDto.de(critereRepo.save(c));
    }
}
