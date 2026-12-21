package com.qualiapproche.planification.remontee;

import com.qualiapproche.common.enumeration.StatutRemontee;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Component
@RequiredArgsConstructor
public class RondeDesQualifications {

    private final PropositionRemonteeRepository depot;
    private final NotificationRemontee notifications;
    private final ReglagesRemontees reglages;

    @Transactional
    @Scheduled(cron = "${qualisira.remontees.hors-delai-cron:0 0 7 * * *}")
    public void alerterLesRetards() {
        Instant maintenant = reglages.maintenant();
        depot.findAllByStatutAndEcheanceQualificationLeLessThanEqual(StatutRemontee.A_QUALIFIER, maintenant)
                .stream()
                .filter(p -> p.getAlerteHorsDelaiLe() == null)
                .forEach(p -> {
                    notifications.horsDelai(p);
                    p.setAlerteHorsDelaiLe(maintenant);
                    depot.save(p);
                });
    }
}
