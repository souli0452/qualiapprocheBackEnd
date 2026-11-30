package com.qualiapproche.planification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * planification-service : le pilotage par processus (M15).
 *
 * <p>Objectifs et indicateurs de chaque processus, résultats de mesure, indice de performance et
 * alertes. Le processus est une structure du référentiel ; les pilotes et copilotes sont les
 * porteurs des rôles PILOTE et COPILOTE dans cette structure.</p>
 */
@SpringBootApplication(scanBasePackages = {"com.qualiapproche.planification", "com.qualiapproche.common.config"})
@EnableDiscoveryClient
@EnableFeignClients
@EnableScheduling
public class PlanificationApplication {

    public static void main(String[] args) {
        SpringApplication.run(PlanificationApplication.class, args);
    }
}
