package com.qualiapproche.planification.job;

import com.qualiapproche.planification.service.RisqueService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.UUID;

/**
 * La ronde des revues (réponses n° 10 et C10) : chaque matin, les risques sous surveillance dont la
 * date de revue est échue sont rouverts en réévaluation, dans une nouvelle instance du circuit de
 * revue.
 *
 * <p>Chaque risque dans sa propre transaction : l'échec de l'un — moteur injoignable, circuit de
 * revue absent — n'arrête pas la ronde, et le risque resté sous surveillance sera repris le
 * lendemain.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RondeDesRevues {

    private final RisqueService risques;

    @SchedulerLock(name = "risques-ronde-des-revues-de-risques", lockAtMostFor = "PT30M", lockAtLeastFor = "PT10M")
    public void ronde() {
        LocalDate jour = LocalDate.now();
        int rouverts = 0;
        int enEchec = 0;
        for (UUID id : risques.revuesEchues(jour)) {
            try {
                if (risques.rouvrirSiRevueEchue(id, jour)) {
                    rouverts++;
                }
            } catch (RuntimeException e) {
                enEchec++;
                log.error("Ronde des revues : le risque {} n'a pas pu être rouvert : {}", id, e.getMessage());
            }
        }
        if (rouverts > 0 || enEchec > 0) {
            log.info("Ronde des revues : {} risque(s) rouvert(s), {} en échec.", rouverts, enEchec);
        }
    }
}
