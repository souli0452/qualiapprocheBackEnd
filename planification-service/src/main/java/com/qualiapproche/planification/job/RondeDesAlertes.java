package com.qualiapproche.planification.job;

import com.qualiapproche.planification.entities.Objectif;
import com.qualiapproche.planification.enumeration.StatutExercice;
import com.qualiapproche.planification.repository.ExerciceRepository;
import com.qualiapproche.planification.repository.ObjectifRepository;
import com.qualiapproche.planification.service.MoteurDAlertes;
import com.qualiapproche.planification.service.MoteurDeCalcul;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * La ronde du matin (UC-24, traitement planifié) : les alertes liées aux dates — mesures en retard,
 * résultats qui attendent — apparaissent sans qu'aucune saisie ne les déclenche.
 *
 * <p>Pour chaque processus d'un exercice ouvert : le calcul est repris (compteurs de retard de ses
 * instantanés), puis ses alertes. Chaque processus dans sa propre transaction : l'échec de l'un
 * n'arrête pas la ronde. Enfin, les alertes restées sans notification sont reprises.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RondeDesAlertes {

    private final ObjectifRepository objectifs;
    private final ExerciceRepository exercices;
    private final MoteurDeCalcul moteur;
    private final MoteurDAlertes alertes;

    private record Processus(UUID structureId, UUID exerciceId, UUID directionId) {
    }

    @Scheduled(cron = "${qualisira.pilotage.alertes-cron:0 0 6 * * *}")
    @SchedulerLock(name = "planification-ronde-des-alertes", lockAtMostFor = "PT30M", lockAtLeastFor = "PT1M")
    public void ronde() {
        Set<Processus> processus = new LinkedHashSet<>();
        for (Objectif o : objectifs.findAllByActifTrue()) {
            if (o.getDirectionId() != null && exercices.findById(o.getExerciceId())
                    .map(e -> e.getStatut() == StatutExercice.OUVERT).orElse(false)) {
                processus.add(new Processus(o.getStructureId(), o.getExerciceId(), o.getDirectionId()));
            }
        }
        int enEchec = 0;
        for (Processus p : processus) {
            try {
                moteur.recalculerProcessus(p.structureId(), p.exerciceId(), p.directionId());
            } catch (RuntimeException e) {
                enEchec++;
                log.error("Ronde des alertes : le processus {} n'a pas pu être repris : {}", p.structureId(), e.getMessage());
            }
        }
        alertes.notifierLesRetardataires();
        log.info("Ronde des alertes : {} processus repris, {} en échec.", processus.size() - enEchec, enEchec);
    }
}
