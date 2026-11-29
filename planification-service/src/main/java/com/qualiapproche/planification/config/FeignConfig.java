package com.qualiapproche.planification.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qualiapproche.common.feign.ApiResponseFeignDecoder;
import com.qualiapproche.common.feign.JetonDuService;
import com.qualiapproche.common.feign.RelaisDeLUtilisateur;
import feign.RequestInterceptor;
import feign.codec.Decoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Les appels de planification-service vers ses voisins, montés avec les briques partagées de common. */
@Configuration
public class FeignConfig {

    @Bean
    public JetonDuService jetonDuService(@Value("${qualisira.jeton-de-service.client-id:quali-sira}") String clientId,
                                         @Value("${qualisira.jeton-de-service.client-secret:}") String clientSecret,
                                         @Value("${qualisira.jeton-de-service.token-uri:}") String tokenUri) {
        return new JetonDuService(clientId, clientSecret, tokenUri);
    }

    @Bean
    public RequestInterceptor relaisDeLUtilisateur(JetonDuService jetonDuService) {
        return new RelaisDeLUtilisateur(jetonDuService);
    }

    /** Défait l'enveloppe {@code ApiResponse} que GlobalResponseHandler pose sur toute réponse. */
    @Bean
    public Decoder decodeurDEnveloppe(ObjectMapper objectMapper) {
        return new ApiResponseFeignDecoder(objectMapper);
    }
}
