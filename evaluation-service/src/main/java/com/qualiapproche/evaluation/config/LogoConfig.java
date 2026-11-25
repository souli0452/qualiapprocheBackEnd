package com.qualiapproche.evaluation.config;

import com.qualiapproche.common.utils.LogoDeLOrganisation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Le chargeur du logo de l'organisation, pour l'en-tête des plans et rapports d'audit exportés. */
@Configuration
public class LogoConfig {

    @Bean
    public LogoDeLOrganisation logoDeLOrganisation(@Value("${qualisira.logo.http-admis:false}") boolean httpAdmis) {
        return new LogoDeLOrganisation(httpAdmis);
    }
}
