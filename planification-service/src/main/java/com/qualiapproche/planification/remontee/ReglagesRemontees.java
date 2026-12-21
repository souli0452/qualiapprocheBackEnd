package com.qualiapproche.planification.remontee;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "qualisira.remontees")
public class ReglagesRemontees {

    private Duration delaiQualification = Duration.ofDays(3);
    private Clock horloge = Clock.systemUTC();

    public Instant maintenant() {
        return Instant.now(horloge);
    }

    public Instant echeance(Instant reception) {
        return reception.plus(delaiQualification);
    }
}
