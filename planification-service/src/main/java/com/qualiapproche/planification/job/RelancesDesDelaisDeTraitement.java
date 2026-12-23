package com.qualiapproche.planification.job;

import com.qualiapproche.common.enumeration.GraviteNotification;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.StatutRisque;
import com.qualiapproche.planification.repository.RisqueRepository;
import com.qualiapproche.planification.service.Cloche;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * La relance des traitements arrivés à échéance (réponse C8) : le responsable du risque est prévenu
 * le jour J, puis le message compte les jours de retard sur la même ligne de sa cloche.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RelancesDesDelaisDeTraitement {

    static final String CODE = "RISQUE_DELAI_TRAITEMENT";

    private final RisqueRepository depot;
    private final Cloche cloche;

    @SchedulerLock(name = "risques-relances-des-delais-de-traitement", lockAtMostFor = "PT30M", lockAtLeastFor = "PT10M")
    public void ronde() {
        ronde(LocalDate.now());
    }

    void ronde(LocalDate jour) {
        int relances = 0;
        int enEchec = 0;
        for (Risque risque : depot.findAllByStatutAndArchiveFalseAndDateEcheanceTraitementLessThanEqual(
                StatutRisque.EN_TRAITEMENT, jour)) {
            try {
                if (relancer(risque, jour)) {
                    relances++;
                }
            } catch (RuntimeException e) {
                enEchec++;
                log.error("Relance du délai de traitement du risque {} impossible : {}", risque.getId(), e.getMessage());
            }
        }
        if (relances > 0 || enEchec > 0) {
            log.info("Délais de traitement des risques : {} relance(s), {} en échec.", relances, enEchec);
        }
    }

    private boolean relancer(Risque risque, LocalDate jour) {
        if (risque.getResponsableId() == null || risque.getResponsableId().isBlank()) {
            return false;
        }
        long retard = ChronoUnit.DAYS.between(risque.getDateEcheanceTraitement(), jour);
        String message = retard == 0
                ? "Le traitement du risque " + risque.getReference() + " arrive à échéance aujourd'hui."
                : "Le traitement du risque " + risque.getReference() + " dépasse son échéance de "
                        + retard + (retard > 1 ? " jours." : " jour.");
        String cle = CODE + ":" + risque.getId() + ":" + risque.getDateEcheanceTraitement();
        cloche.sonner(Cloche.Source.RISQUE, risque.getResponsableId(), cle, CODE, "Délai de traitement — " + risque.getReference(),
                message, risque.getProcessusId(), risque.getId().toString(), "RISQUE",
                retard > 0 ? GraviteNotification.URGENT : GraviteNotification.ATTENTION);
        return true;
    }
}
