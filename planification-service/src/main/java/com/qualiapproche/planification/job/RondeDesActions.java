package com.qualiapproche.planification.job;

import com.qualiapproche.planification.entities.ActionDuRegistre;
import com.qualiapproche.planification.service.RappelsDesActions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** La ronde du matin des actions du registre : {@link RappelsDesActions} dit qui prévenir. */
@Slf4j
@Component
@RequiredArgsConstructor
public class RondeDesActions {

    private final RappelsDesActions rappels;

    @SchedulerLock(name = "risques-rappels-des-actions", lockAtMostFor = "PT30M", lockAtLeastFor = "PT10M")
    public void ronde() {
        ronde(LocalDate.now());
    }

    void ronde(LocalDate jour) {
        for (ActionDuRegistre action : rappels.aSuivre()) {
            try {
                rappels.examiner(action, jour);
            } catch (RuntimeException e) {
                log.error("Rappel de l'action {} impossible : {}", action.getId(), e.getMessage());
            }
        }
    }
}
