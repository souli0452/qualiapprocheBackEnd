package com.qualiapproche.workflow.config;

import com.qualiapproche.workflow.service.RelancesWorkflowService;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "workflow.relances", name = "actif", havingValue = "true", matchIfMissing = true)
public class PlanificateurRelancesWorkflow {

    private final RelancesWorkflowService relances;

    @Scheduled(cron = "${workflow.relances.cron:0 15 6 * * *}",
            zone = "${workflow.relances.fuseau:Africa/Ouagadougou}")
    @SchedulerLock(name = "workflow-relances-etapes", lockAtMostFor = "PT20M", lockAtLeastFor = "PT1M")
    public void relancerLesEtapesEnRetard() {
        relances.executer(LocalDate.now());
    }
}
