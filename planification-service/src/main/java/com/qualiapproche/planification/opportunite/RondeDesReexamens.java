package com.qualiapproche.planification.opportunite;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.UUID;

/** La reprise quotidienne des opportunités reportées parvenues à leur date de réexamen. */
@Slf4j
@Component
@RequiredArgsConstructor
public class RondeDesReexamens {

    private final OpportuniteService opportunites;

    @Scheduled(cron = "${qualisira.opportunites.reexamens-cron:0 40 6 * * *}")
    @SchedulerLock(name = "risques-ronde-des-reexamens-opportunites", lockAtMostFor = "PT30M", lockAtLeastFor = "PT1M")
    public void ronde() {
        LocalDate jour = LocalDate.now();
        int rouverts = 0;
        int enEchec = 0;
        for (UUID id : opportunites.reexamensEchus(jour)) {
            try {
                if (opportunites.rouvrirSiReexamenEchu(id, jour)) {
                    rouverts++;
                }
            } catch (RuntimeException e) {
                enEchec++;
                log.error("Ronde des réexamens : l'opportunité {} n'a pas pu être rouverte : {}", id, e.getMessage());
            }
        }
        if (rouverts > 0 || enEchec > 0) {
            log.info("Ronde des réexamens : {} opportunité(s) rouverte(s), {} en échec.", rouverts, enEchec);
        }
    }
}
