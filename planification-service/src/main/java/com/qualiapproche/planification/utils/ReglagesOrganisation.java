package com.qualiapproche.planification.utils;

import com.qualiapproche.planification.client.ParametresClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * Les réglages de l'organisation, relus au plus toutes les cinq minutes.
 *
 * <p>Le référentiel injoignable n'arrête rien : les dernières valeurs connues restent en vigueur, et
 * la lecture est retentée une minute plus tard.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReglagesOrganisation {

    private static final Duration RETENTION = Duration.ofMinutes(5);
    private static final Duration NOUVEL_ESSAI = Duration.ofMinutes(1);

    private final ParametresClient client;

    private Map<String, String> valeurs = Map.of();
    private Instant peremption = Instant.EPOCH;

    /** Valeur d'un réglage, ou {@code null} s'il n'est pas renseigné. */
    public String valeur(String cle) {
        return valeurs(Instant.now()).get(cle);
    }

    synchronized Map<String, String> valeurs(Instant maintenant) {
        if (maintenant.isBefore(peremption)) {
            return valeurs;
        }
        try {
            Map<String, String> lues = client.valeursPubliques();
            valeurs = lues != null ? lues : Map.of();
            peremption = maintenant.plus(RETENTION);
        } catch (RuntimeException e) {
            log.warn("Réglages de l'organisation indisponibles, les derniers connus s'appliquent : {}", e.getMessage());
            peremption = maintenant.plus(NOUVEL_ESSAI);
        }
        return valeurs;
    }
}
