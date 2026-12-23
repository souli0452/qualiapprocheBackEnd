package com.qualiapproche.common.utils;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Optional;

/**
 * Dit si l'heure d'une tâche vient de passer, quand cette heure peut changer en cours de route.
 *
 * <p>{@code @Scheduled(cron = …)} lit son heure une seule fois, au démarrage. Ici, une horloge
 * interroge l'échéance à intervalle court, avec l'heure en vigueur à cet instant : la tâche est due
 * si l'heure tombe entre l'interrogation précédente et celle-ci. Une interrogation retardée par une
 * tâche longue ne fait donc rien manquer.</p>
 *
 * <p>L'heure saisie par l'organisation l'emporte ; à défaut, ou si elle est illisible, c'est le cron
 * de la configuration du service. Avec une heure saisie, la tâche ne part qu'une fois par jour : la
 * reculer après son passage la reporte au lendemain, au lieu de la rejouer.</p>
 */
public final class EcheanceQuotidienne {

    /** {@code null} : tâche coupée par configuration. */
    private final CronExpression cronParDefaut;
    private Instant derniereInterrogation;
    private LocalDate dernierPassage;

    /**
     * @param cronParDefaut cron Spring à six champs, ou {@code -} pour une tâche coupée
     * @param depart        les heures antérieures à cet instant sont ignorées
     * @throws IllegalArgumentException si le cron est invalide : le service refuse de démarrer, comme
     *                                  avec {@code @Scheduled}
     */
    public EcheanceQuotidienne(String cronParDefaut, Instant depart) {
        this.cronParDefaut = Scheduled.CRON_DISABLED.equals(cronParDefaut) ? null : CronExpression.parse(cronParDefaut);
        this.derniereInterrogation = depart;
    }

    /**
     * @param heureSaisie heure réglée par l'organisation, {@code null} si elle ne l'est pas
     * @param fuseau      fuseau dans lequel l'heure se lit
     * @param maintenant  instant de l'interrogation
     * @return vrai une seule fois par échéance
     */
    public synchronized boolean estDue(String heureSaisie, ZoneId fuseau, Instant maintenant) {
        ZonedDateTime precedente = derniereInterrogation.atZone(fuseau);
        ZonedDateTime courante = maintenant.atZone(fuseau);
        derniereInterrogation = maintenant;

        Optional<LocalTime> heure = FormatsDesReglages.heure(heureSaisie);
        CronExpression cron = heure
                .map(h -> CronExpression.parse("0 " + h.getMinute() + " " + h.getHour() + " * * *"))
                .orElse(cronParDefaut);
        if (cron == null) {
            return false;
        }
        ZonedDateTime prochaine = cron.next(precedente);
        if (prochaine == null || prochaine.isAfter(courante)) {
            return false;
        }
        if (heure.isPresent() && courante.toLocalDate().equals(dernierPassage)) {
            return false;
        }
        dernierPassage = courante.toLocalDate();
        return true;
    }
}
