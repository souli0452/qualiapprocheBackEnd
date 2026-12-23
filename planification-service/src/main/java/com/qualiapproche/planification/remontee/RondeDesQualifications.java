package com.qualiapproche.planification.remontee;

import com.qualiapproche.common.enumeration.StatutRemontee;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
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
    @SchedulerLock(name = "remontees-ronde-des-qualifications", lockAtMostFor = "PT30M", lockAtLeastFor = "PT10M")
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
