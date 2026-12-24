package com.qualiapproche.contexte.job;

import com.qualiapproche.contexte.service.RecapitulatifService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.UUID;

/** Le récapitulatif du matin, après les rondes qui ouvrent les revues et relancent les actions. */
@Slf4j
@Component
@RequiredArgsConstructor
public class RondeDuRecapitulatif {

    private final RecapitulatifService recapitulatif;

    @Scheduled(cron = "${qualisira.enjeux.recapitulatif-cron:0 15 7 * * *}")
    @SchedulerLock(name = "enjeux-recapitulatif", lockAtMostFor = "PT30M", lockAtLeastFor = "PT10M")
    public void ronde() {
        ronde(LocalDate.now());
    }

    void ronde(LocalDate jour) {
        for (UUID directionId : recapitulatif.attendus(jour)) {
            try {
                recapitulatif.envoyer(directionId, jour);
            } catch (RuntimeException e) {
                log.error("Récapitulatif des enjeux de la direction {} non envoyé : {}", directionId, e.getMessage());
            }
        }
    }
}
