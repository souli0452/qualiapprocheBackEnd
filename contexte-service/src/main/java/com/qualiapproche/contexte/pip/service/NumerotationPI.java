package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.contexte.pip.entities.SerieNumero;
import com.qualiapproche.contexte.pip.repository.SerieNumeroPIRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Year;

@Component
public class NumerotationPI {

    private final SerieNumeroPIRepository serieRepo;

    public NumerotationPI(SerieNumeroPIRepository serieRepo) {
        this.serieRepo = serieRepo;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String prochainPI() {
        return formater("PI", "PI-");
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String prochainExigence() {
        return formater("EXI", "EXI-");
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String prochainRevue() {
        return formater("REV", "REV-PI-");
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String prochainConflit() {
        return formater("CONF", "CONF-");
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String prochainReleve() {
        return formater("REL", "REL-PI-");
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String prochainCampagne() {
        return formater("CAMP", "CAMP-PI-");
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String prochainAction() {
        return formater("ACT", "ACT-PI-");
    }

    private String formater(String base, String prefixe) {
        int annee = Year.now().getValue();
        String cle = base + "-" + annee;
        SerieNumero serie = serieRepo.trouverAvecVerrou(cle)
                .orElseGet(() -> serieRepo.save(new SerieNumero(cle)));
        long num = serie.incrementerEtObtenir();
        return prefixe + annee + "-" + String.format("%03d", num);
    }
}
