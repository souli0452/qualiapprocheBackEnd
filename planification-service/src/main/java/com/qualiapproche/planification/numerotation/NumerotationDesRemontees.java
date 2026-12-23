package com.qualiapproche.planification.numerotation;

import com.qualiapproche.common.serie.AttributionDeNumero;
import com.qualiapproche.common.serie.StrategieDeSerie;
import com.qualiapproche.planification.entities.SerieNumero;
import com.qualiapproche.planification.repository.PropositionRemonteeRepository;
import com.qualiapproche.planification.repository.SerieNumeroRepository;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class NumerotationDesRemontees {

    record Contexte(UUID directionId, int annee) {
    }

    private final AttributionDeNumero<SerieNumero> attribution;
    private final PropositionRemonteeRepository propositions;

    public NumerotationDesRemontees(SerieNumeroRepository series, PropositionRemonteeRepository propositions) {
        this.attribution = new AttributionDeNumero<>(series);
        this.propositions = propositions;
    }

    public String remontee(UUID directionId, int annee) {
        return attribution.attribuer(STRATEGIE, new Contexte(directionId, annee),
                reference -> propositions.existsByDirectionIdAndReference(directionId, reference));
    }

    static final StrategieDeSerie<Contexte> STRATEGIE = new StrategieDeSerie<>() {
        @Override
        public String cle(Contexte c) {
            return "REM|" + c.directionId() + "|" + c.annee();
        }

        @Override
        public long valeurInitiale(Contexte c) {
            return 0;
        }

        @Override
        public String formater(Contexte c, long rang) {
            return String.format("REM-%d-%03d", c.annee(), rang);
        }
    };
}
