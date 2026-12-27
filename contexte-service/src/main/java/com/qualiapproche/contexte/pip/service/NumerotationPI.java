package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.contexte.pip.entities.SerieNumero;
import com.qualiapproche.contexte.pip.repository.SerieNumeroPIRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Year;
import java.util.UUID;

@Component
public class NumerotationPI {

    private final SerieNumeroPIRepository serieRepo;

    public NumerotationPI(SerieNumeroPIRepository serieRepo) {
        this.serieRepo = serieRepo;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String prochainPI(UUID directionId) {
        return formater("PI", "PI-", directionId);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String prochainExigence(UUID directionId) {
        return formater("EXI", "EXI-", directionId);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String prochainRevue(UUID directionId) {
        return formater("REV", "REV-PI-", directionId);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String prochainConflit(UUID directionId) {
        return formater("CONF", "CONF-", directionId);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String prochainReleve(UUID directionId) {
        return formater("REL", "REL-PI-", directionId);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String prochainCampagne(UUID directionId) {
        return formater("CAMP", "CAMP-PI-", directionId);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String prochainAction(UUID directionId) {
        return formater("ACT", "ACT-PI-", directionId);
    }

    private String formater(String base, String prefixe, UUID directionId) {
        int annee = Year.now().getValue();
        String cle = base + "|" + directionId + "|" + annee;
        SerieNumero serie = serieRepo.trouverAvecVerrou(cle)
                .orElseGet(() -> serieRepo.save(new SerieNumero(cle)));
        long num = serie.incrementerEtObtenir();
        return prefixe + annee + "-" + String.format("%03d", num);
    }
}
