package com.qualiapproche.contexte.pip.messagerie;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.Courriels;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class MessageriePIPConfig {

    @Bean
    public BoiteDEnvoi<MessageSortantPIP> boiteDEnvoiPIP(MessageSortantPIPRepository depot,
                                                          ObjectMapper objectMapper,
                                                          ObjectProvider<JmsTemplate> courtier,
                                                          PlatformTransactionManager transactions) {
        return new BoiteDEnvoi<>(depot, MessageSortantPIP::new, objectMapper, courtier, transactions);
    }

    @Bean
    public Courriels courriels(BoiteDEnvoi<MessageSortantPIP> boiteDEnvoiPIP) {
        return new Courriels(boiteDEnvoiPIP);
    }
}
