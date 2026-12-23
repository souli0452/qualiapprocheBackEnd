package com.qualiapproche.planification.numerotation;

import com.qualiapproche.common.serie.AttributionDeNumero;
import com.qualiapproche.common.serie.StrategieDeSerie;
import com.qualiapproche.planification.entities.SerieNumero;
import com.qualiapproche.planification.repository.RisqueRepository;
import com.qualiapproche.planification.repository.SerieNumeroRepository;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Les références des risques : {@code R-AAAA-NNN}, une série par direction et par année
 * (réponse n° 24). Attribuées dans la transaction de création, sous verrou.
 */
@Component
public class NumerotationDesRisques {

    record Contexte(UUID directionId, int annee) {
    }

    private final AttributionDeNumero<SerieNumero> attribution;
    private final RisqueRepository risques;

    public NumerotationDesRisques(SerieNumeroRepository series, RisqueRepository risques) {
        this.attribution = new AttributionDeNumero<>(series);
        this.risques = risques;
    }

    public String risque(UUID directionId, int annee) {
        return attribution.attribuer(STRATEGIE, new Contexte(directionId, annee),
                reference -> risques.existsByDirectionIdAndReference(directionId, reference));
    }

    static final StrategieDeSerie<Contexte> STRATEGIE = new StrategieDeSerie<>() {

        @Override
        public String cle(Contexte c) {
            return "R|" + c.directionId() + "|" + c.annee();
        }

        @Override
        public long valeurInitiale(Contexte c) {
            return 0;
        }

        /** Trois chiffres au moins : R-2026-001. */
        @Override
        public String formater(Contexte c, long rang) {
            return String.format("R-%d-%03d", c.annee(), rang);
        }
    };
}
