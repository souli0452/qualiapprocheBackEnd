package com.qualiapproche.planification.job;

import com.qualiapproche.planification.entities.IndicateurSuivi;
import com.qualiapproche.planification.service.SurveillanceKriService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Slf4j
@Component
@RequiredArgsConstructor
public class RondeDesMesures {

    private final SurveillanceKriService surveillance;

    @SchedulerLock(name = "risques-ronde-des-mesures-kri", lockAtMostFor = "PT30M", lockAtLeastFor = "PT10M")
    public void ronde() {
        LocalDate jour = LocalDate.now();
        int echecs = 0;
        for (IndicateurSuivi indicateur : surveillance.indicateursDus(jour)) {
            try {
                surveillance.rappelerMesureDue(indicateur.getId(), jour);
            } catch (RuntimeException e) {
                echecs++;
                log.error("Ronde des mesures : indicateur {} en échec : {}", indicateur.getId(), e.getMessage());
            }
        }
        if (echecs > 0) {
            log.info("Ronde des mesures terminée avec {} indicateur(s) en échec.", echecs);
        }
    }
}
