package com.qualiapproche.contexte.pip.messagerie;

import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.RelaisDesMessages;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Le relais de la boîte d'envoi PIP.
 *
 * <p>Les verrous ShedLock portent le suffixe {@code -pip-} pour ne pas entrer en
 * concurrence avec le relais principal du service (C6).</p>
 */
@Component
public class RelaisDesMessagesPIP extends RelaisDesMessages {

    public RelaisDesMessagesPIP(BoiteDEnvoi<MessageSortantPIP> boiteDEnvoiPIP) {
        super(boiteDEnvoiPIP);
    }

    @Override
    @Scheduled(fixedDelayString = "${qualisira.messagerie.relais-ms:10000}",
            initialDelayString = "${qualisira.messagerie.premier-relais-ms:15000}")
    @SchedulerLock(name = "${spring.application.name}-pip-relais",
            lockAtMostFor = "PT10M", lockAtLeastFor = "PT2S")
    public void relayer() {
        super.relayer();
    }

    @Override
    @Scheduled(cron = "${qualisira.messagerie.purge-cron:0 15 3 * * *}")
    @SchedulerLock(name = "${spring.application.name}-pip-purge", lockAtMostFor = "PT30M")
    public void purger() {
        super.purger();
    }
}
