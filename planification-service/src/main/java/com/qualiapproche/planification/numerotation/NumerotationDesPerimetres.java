package com.qualiapproche.planification.numerotation;

import com.qualiapproche.common.serie.AttributionDeNumero;
import com.qualiapproche.common.serie.StrategieDeSerie;
import com.qualiapproche.planification.entities.SerieNumero;
import com.qualiapproche.planification.repository.PerimetreRepository;
import com.qualiapproche.planification.repository.SerieNumeroRepository;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class NumerotationDesPerimetres {

    record Contexte(UUID directionId, int annee) {
    }

    private final AttributionDeNumero<SerieNumero> attribution;
    private final PerimetreRepository perimetres;

    public NumerotationDesPerimetres(SerieNumeroRepository series, PerimetreRepository perimetres) {
        this.attribution = new AttributionDeNumero<>(series);
        this.perimetres = perimetres;
    }

    public String perimetre(UUID directionId, int annee) {
        return attribution.attribuer(STRATEGIE, new Contexte(directionId, annee),
                reference -> perimetres.existsByDirectionIdAndReference(directionId, reference));
    }

    static final StrategieDeSerie<Contexte> STRATEGIE = new StrategieDeSerie<>() {
        @Override
        public String cle(Contexte c) {
            return "PER|" + c.directionId() + "|" + c.annee();
        }

        @Override
        public long valeurInitiale(Contexte c) {
            return 0;
        }

        @Override
        public String formater(Contexte c, long rang) {
            return String.format("PER-%d-%03d", c.annee(), rang);
        }
    };
}
