package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.pip.dto.ConfigurationPIPDto;
import com.qualiapproche.contexte.pip.dto.ConfigurationPIPSaisie;
import com.qualiapproche.contexte.pip.dto.CriterePertinenceDto;
import com.qualiapproche.contexte.pip.dto.CriterePertinenceSaisie;
import com.qualiapproche.contexte.pip.entities.ConfigurationPIP;
import com.qualiapproche.contexte.pip.entities.CriterePertinence;
import com.qualiapproche.contexte.pip.enumeration.Pertinence;
import com.qualiapproche.contexte.pip.repository.ConfigurationPIPRepository;
import com.qualiapproche.contexte.pip.repository.CriterePertinenceRepository;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ConfigurationPIPService {

    /** Seuils et fréquences de révision pour une direction. Valeurs ISO 9001 par défaut. */
    public record Reglages(int seuilPertinente, int seuilAReexaminer,
                           int freqHauteMois, int freqStandardMois, int freqNonPertinenteMois) {

        /** La prochaine revue se compte du jour, à la fréquence que commande la pertinence. */
        public LocalDate prochaineRevue(Pertinence pertinence) {
            return LocalDate.now().plusMonths(switch (pertinence) {
                case PERTINENTE -> freqHauteMois;
                case A_REEXAMINER -> freqStandardMois;
                case NON_PERTINENTE -> freqNonPertinenteMois;
            });
        }
    }

    /** Ce que totalisent les poids des critères actifs : le score se lit sur cent. */
    static final int POIDS_TOTAL = 100;

    private final ConfigurationPIPRepository configRepo;
    private final CriterePertinenceRepository critereRepo;
    private final CritereParDefaut critereParDefaut;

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
        if (saisie.seuilAReexaminer() >= saisie.seuilPertinente()) {
            throw Saisie.refus("Le seuil « à réexaminer » doit être inférieur au seuil « pertinente ».");
        }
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

    /**
     * Les critères s'enregistrent un par un : leur total peut rester sous 100 le temps d'une révision,
     * jamais le dépasser. L'évaluation, elle, exige 100 exactement.
     */
    @Transactional
    public CriterePertinenceDto enregistrerCritere(CriterePertinenceSaisie saisie) {
        UUID dir = DirectionCourante.exiger();
        int autres = critereRepo.findByDirectionIdAndActifTrueOrderByOrdre(dir).stream()
                .filter(c -> !c.getCode().equals(saisie.code())).mapToInt(CriterePertinence::getPoids).sum();
        if (saisie.actif() && autres + saisie.poids() > POIDS_TOTAL) {
            throw Saisie.refus("Les autres critères actifs pèsent déjà " + autres + " : ce critère ne peut pas dépasser "
                    + Math.max(0, POIDS_TOTAL - autres) + ". Réduisez d'abord un autre poids.");
        }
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
