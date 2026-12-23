package com.qualiapproche.planification.reglages;

import com.qualiapproche.common.utils.ClesReglages;
import com.qualiapproche.common.utils.EcheanceQuotidienne;
import com.qualiapproche.planification.opportunite.RondeDesReexamens;
import com.qualiapproche.planification.remontee.RondeDesQualifications;
import com.qualiapproche.planification.risque.RelancesDesDelaisDeTraitement;
import com.qualiapproche.planification.risque.RondeDesRevues;
import com.qualiapproche.planification.surveillance.RondeDesMesures;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

/**
 * Déclenche les rondes des risques, des opportunités et des remontées à l'heure réglée par
 * l'organisation, sans redémarrage quand elle change.
 *
 * <p>Une heure non renseignée vient de la configuration du service. Les rondes sont appelées par
 * leur bean, donc sous leur verrou : deux instances ne les déroulent pas deux fois.</p>
 */
@Slf4j
@Component
public class HorlogeDesRondes {

    private record Ronde(String cle, EcheanceQuotidienne echeance, Runnable tache) { }

    private final ReglagesOrganisation reglages;
    private final List<Ronde> rondes;

    public HorlogeDesRondes(ReglagesOrganisation reglages,
                            RelancesDesDelaisDeTraitement delais,
                            RondeDesRevues revues,
                            RondeDesReexamens reexamens,
                            RondeDesMesures mesures,
                            RondeDesQualifications qualifications,
                            @Value("${qualisira.risques.delais-cron:0 15 6 * * *}") String cronDelais,
                            @Value("${qualisira.risques.revues-cron:0 30 6 * * *}") String cronRevues,
                            @Value("${qualisira.opportunites.reexamens-cron:0 40 6 * * *}") String cronReexamens,
                            @Value("${qualisira.risques.mesures-cron:0 0 7 * * *}") String cronMesures,
                            @Value("${qualisira.remontees.hors-delai-cron:0 0 7 * * *}") String cronHorsDelai) {
        this.reglages = reglages;
        Instant depart = Instant.now();
        this.rondes = List.of(
                new Ronde(ClesReglages.RISQUES_DELAIS_HEURE, new EcheanceQuotidienne(cronDelais, depart), delais::ronde),
                new Ronde(ClesReglages.RISQUES_REVUES_HEURE, new EcheanceQuotidienne(cronRevues, depart), revues::ronde),
                new Ronde(ClesReglages.OPPORTUNITES_REEXAMENS_HEURE, new EcheanceQuotidienne(cronReexamens, depart), reexamens::ronde),
                new Ronde(ClesReglages.RISQUES_MESURES_HEURE, new EcheanceQuotidienne(cronMesures, depart), mesures::ronde),
                new Ronde(ClesReglages.REMONTEES_HORS_DELAI_HEURE, new EcheanceQuotidienne(cronHorsDelai, depart),
                        qualifications::alerterLesRetards));
    }

    @Scheduled(fixedDelayString = "PT30S", initialDelayString = "PT30S")
    public void battre() {
        battre(Instant.now());
    }

    void battre(Instant maintenant) {
        for (Ronde ronde : rondes) {
            if (!ronde.echeance().estDue(reglages.valeur(ronde.cle()), ZoneId.systemDefault(), maintenant)) {
                continue;
            }
            try {
                ronde.tache().run();
            } catch (RuntimeException e) {
                // Une ronde en échec ne prive pas les suivantes de leur passage.
                log.error("Ronde {} en échec", ronde.cle(), e);
            }
        }
    }
}
