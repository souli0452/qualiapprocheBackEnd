package com.qualiapproche.workflow.config;

import com.qualiapproche.workflow.service.RelancesWorkflowService;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Le passage quotidien des relances, sous verrou. {@link HorlogeDesRelances} en décide l'heure.
 *
 * <p>Le verrou est gardé dix minutes : les horloges de deux instances ne battent pas au même moment,
 * et la seconde ne doit pas trouver le verrou déjà rendu.</p>
 */
@Component
@RequiredArgsConstructor
public class PlanificateurRelancesWorkflow {

    private final RelancesWorkflowService relances;

    @SchedulerLock(name = "workflow-relances-etapes", lockAtMostFor = "PT20M", lockAtLeastFor = "PT10M")
    public void relancerLesEtapesEnRetard() {
        relances.executer(LocalDate.now());
    }
}
