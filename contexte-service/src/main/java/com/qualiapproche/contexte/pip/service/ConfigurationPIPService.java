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

    /** Seuils et fréquences de révision pour une direction (L2, L3). Valeurs ISO 9001 par défaut. */
    public record Reglages(int seuilPertinente, int seuilAReexaminer,
                           int freqHauteMois, int freqStandardMois, int freqNonPertinenteMois) { }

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

    /** Retourne les réglages de la direction, ou les valeurs ISO 9001 par défaut. */
    public Reglages reglages(UUID directionId) {
        return configRepo.findByDirectionId(directionId)
                .map(c -> new Reglages(c.getSeuilPertinente(), c.getSeuilAReexaminer(),
                        c.getFreqHauteMois(), c.getFreqStandardMois(), c.getFreqNonPertinenteMois()))
                .orElse(new Reglages(60, 40, 6, 12, 24));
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
                        .seuilPertinente(60)
                        .seuilAReexaminer(40)
                        .freqHauteMois(6)
                        .freqStandardMois(12)
                        .freqNonPertinenteMois(24)
                        .delaiRelanceJours(30)
                        .activationsConflit(false)
                        .build());
        config.setSeuilPertinente(saisie.seuilPertinente());
        config.setSeuilAReexaminer(saisie.seuilAReexaminer());
        config.setFreqHauteMois(saisie.freqHauteMois());
        config.setFreqStandardMois(saisie.freqStandardMois());
        config.setFreqNonPertinenteMois(saisie.freqNonPertinenteMois());
        config.setDelaiRelanceJours(saisie.delaiRelanceJours());
        config.setResponsablePipId(saisie.responsablePipId());
        config.setResponsablePipNom(saisie.responsablePipNom());
        config.setActivationsConflit(saisie.activationsConflit());
        config.setSeuilBudget(saisie.seuilBudget());
        config.setObservations(saisie.observations());
        return ConfigurationPIPDto.de(configRepo.save(config));
    }

    @Transactional
    public void initialiser() {
        UUID dir = DirectionCourante.exiger();
        if (configRepo.findByDirectionId(dir).isEmpty()) {
            ConfigurationPIP config = ConfigurationPIP.builder()
                    .seuilPertinente(60)
                    .seuilAReexaminer(40)
                    .freqHauteMois(6)
                    .freqStandardMois(12)
                    .freqNonPertinenteMois(24)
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
        c.setAide(saisie.aide());
        c.setPoids(saisie.poids());
        c.setDeterminant(saisie.determinant());
        c.setActif(saisie.actif());
        c.setOrdre(saisie.ordre());
        return CriterePertinenceDto.de(critereRepo.save(c));
    }
}
