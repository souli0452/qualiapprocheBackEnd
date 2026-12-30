package com.qualiapproche.planification.service;

import com.qualiapproche.planification.repository.ParametresRemonteeRepository;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Les réglages de réception des remontées. Le délai de qualification se paramètre par direction
 * (écran « Remontées des NC ») : la valeur persistée prime, la propriété
 * {@code qualisira.remontees.delai-qualification} sert de repli.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "qualisira.remontees")
public class ReglagesRemontees {

    private Duration delaiQualification = Duration.ofDays(3);
    private Clock horloge = Clock.systemUTC();

    private final ParametresRemonteeRepository parametres;

    public ReglagesRemontees(ParametresRemonteeRepository parametres) {
        this.parametres = parametres;
    }

    public Instant maintenant() {
        return Instant.now(horloge);
    }

    /** L'échéance de qualification d'une remontée de cette direction. */
    public Instant echeance(UUID directionId, Instant reception) {
        Duration delai = parametres.findByDirectionId(directionId)
                .map(p -> Duration.ofDays(p.getDelaiQualificationJours()))
                .orElse(delaiQualification);
        return reception.plus(delai);
    }
}
