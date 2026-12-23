package com.qualiapproche.planification.numerotation;

import com.qualiapproche.common.serie.AttributionDeNumero;
import com.qualiapproche.common.serie.StrategieDeSerie;
import com.qualiapproche.planification.entities.SerieNumero;
import com.qualiapproche.planification.repository.OpportuniteRepository;
import com.qualiapproche.planification.repository.SerieNumeroRepository;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Les références O-AAAA-NNN, sur une série annuelle propre à chaque direction. */
@Component
public class NumerotationDesOpportunites {

    record Contexte(UUID directionId, int annee) {
    }

    private final AttributionDeNumero<SerieNumero> attribution;
    private final OpportuniteRepository opportunites;

    public NumerotationDesOpportunites(SerieNumeroRepository series, OpportuniteRepository opportunites) {
        this.attribution = new AttributionDeNumero<>(series);
        this.opportunites = opportunites;
    }

    public String opportunite(UUID directionId, int annee) {
        return attribution.attribuer(STRATEGIE, new Contexte(directionId, annee),
                reference -> opportunites.existsByDirectionIdAndReference(directionId, reference));
    }

    static final StrategieDeSerie<Contexte> STRATEGIE = new StrategieDeSerie<>() {
        @Override
        public String cle(Contexte c) {
            return "O|" + c.directionId() + "|" + c.annee();
        }

        @Override
        public long valeurInitiale(Contexte c) {
            return 0;
        }

        @Override
        public String formater(Contexte c, long rang) {
            return String.format("O-%d-%03d", c.annee(), rang);
        }
    };
}
