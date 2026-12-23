package com.qualiapproche.contexte;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * contexte-service : le contexte de l'organisme (ISO 9001 §4.1) — ses enjeux internes et externes,
 * les analyses SWOT et PESTEL dont ils sont issus, et l'évaluation de leur pertinence.
 */
@SpringBootApplication(scanBasePackages = {"com.qualiapproche.contexte", "com.qualiapproche.common.config"})
@EnableDiscoveryClient
@EnableFeignClients
@EnableScheduling
public class ContexteApplication {
    public static void main(String[] args) {
        SpringApplication.run(ContexteApplication.class, args);
    }
}
