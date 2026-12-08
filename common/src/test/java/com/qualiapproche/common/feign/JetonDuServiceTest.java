package com.qualiapproche.common.feign;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Le jeton de service : gardé jusqu'à peu avant son expiration, jamais au-delà. */
class JetonDuServiceTest {

    private static final String URI = "http://keycloak/token";

    private final RestTemplate http = mock(RestTemplate.class);
    private final HorlogeReglable horloge = new HorlogeReglable(Instant.parse("2026-12-05T08:00:00Z"));
    private final JetonDuService service = new JetonDuService("quali-sira", "secret", URI, http, horloge);

    private void keycloakRepond(Object jeton, Object expiresIn) {
        Map<String, Object> corps = new java.util.HashMap<>();
        corps.put("access_token", jeton);
        if (expiresIn != null) {
            corps.put("expires_in", expiresIn);
        }
        when(http.postForEntity(eq(URI), any(HttpEntity.class), eq(Map.class))).thenReturn(ResponseEntity.ok(corps));
    }

    @Test
    void le_jeton_est_garde_jusqu_a_peu_avant_son_expiration() {
        keycloakRepond("j1", 300);

        assertThat(service.obtenir()).isEqualTo("j1");
        horloge.avancer(Duration.ofSeconds(260));
        assertThat(service.obtenir()).isEqualTo("j1");
        verify(http, times(1)).postForEntity(anyString(), any(HttpEntity.class), eq(Map.class));

        horloge.avancer(Duration.ofSeconds(15));
        service.obtenir();
        verify(http, times(2)).postForEntity(anyString(), any(HttpEntity.class), eq(Map.class));
    }

    @Test
    void un_jeton_plus_court_que_la_marge_n_est_pas_garde() {
        keycloakRepond("j1", 20);

        service.obtenir();
        service.obtenir();

        verify(http, times(2)).postForEntity(anyString(), any(HttpEntity.class), eq(Map.class));
    }

    @Test
    void un_echec_ne_laisse_aucun_jeton_et_se_retente_au_prochain_appel() {
        when(http.postForEntity(eq(URI), any(HttpEntity.class), eq(Map.class)))
                .thenThrow(new ResourceAccessException("Read timed out"));

        assertThat(service.obtenir()).isNull();
        assertThat(service.obtenir()).isNull();
        verify(http, times(2)).postForEntity(anyString(), any(HttpEntity.class), eq(Map.class));
    }

    @Test
    void oublier_force_un_nouveau_jeton() {
        keycloakRepond("j1", 300);
        service.obtenir();

        service.oublier();
        service.obtenir();

        verify(http, times(2)).postForEntity(anyString(), any(HttpEntity.class), eq(Map.class));
    }

    @Test
    void sans_secret_aucun_appel() {
        JetonDuService sansSecret = new JetonDuService("quali-sira", " ", URI, http, horloge);

        assertThat(sansSecret.obtenir()).isNull();
        verify(http, never()).postForEntity(anyString(), any(HttpEntity.class), eq(Map.class));
    }

    /** Une horloge que le test fait avancer. */
    private static final class HorlogeReglable extends Clock {
        private Instant maintenant;

        HorlogeReglable(Instant depart) {
            this.maintenant = depart;
        }

        void avancer(Duration duree) {
            maintenant = maintenant.plus(duree);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return maintenant;
        }
    }
}
