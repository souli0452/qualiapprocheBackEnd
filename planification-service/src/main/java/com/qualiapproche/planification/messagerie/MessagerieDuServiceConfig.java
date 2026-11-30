package com.qualiapproche.planification.messagerie;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.Courriels;
import com.qualiapproche.common.messagerie.Dedoublonnage;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * La messagerie du service : la boîte d'envoi (dépôts dans la cloche, courriels), et le
 * dédoublonnage des messages reçus du courtier — un rappel relivré n'est appliqué qu'une fois.
 */
@Configuration
public class MessagerieDuServiceConfig {

    @Bean
    public BoiteDEnvoi<MessageSortant> boiteDEnvoi(MessageSortantRepository depot, ObjectMapper objectMapper,
                                                   ObjectProvider<JmsTemplate> courtier,
                                                   PlatformTransactionManager transactions) {
        return new BoiteDEnvoi<>(depot, MessageSortant::new, objectMapper, courtier, transactions);
    }

    @Bean
    public Courriels courriels(BoiteDEnvoi<MessageSortant> boiteDEnvoi) {
        return new Courriels(boiteDEnvoi);
    }

    @Bean
    public Dedoublonnage<MessageTraite> dedoublonnage(MessageTraiteRepository depot) {
        return new Dedoublonnage<>(depot, MessageTraite::new);
    }
}
