package com.qualiapproche.contexte.numerotation;

import com.qualiapproche.common.serie.AttributionDeNumero;
import com.qualiapproche.common.serie.StrategieDeSerie;
import com.qualiapproche.contexte.entities.SerieNumero;
import com.qualiapproche.contexte.repository.SerieNumeroRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Les références du module : {@code ENJ-AAAA-NNN}, {@code ANC-AAAA-NNN} et {@code A-AAAA-NNN}, sur une série annuelle
 * propre à chaque direction (RG-ENJ-001, 002). Un numéro attribué ne revient jamais.
 */
@Component
public class Numerotation {

    private record Portee(String prefixe, UUID directionId, int annee) {
    }

    private static final StrategieDeSerie<Portee> STRATEGIE = new StrategieDeSerie<>() {
        @Override
        public String cle(Portee p) {
            return p.prefixe() + "|" + p.directionId() + "|" + p.annee();
        }

        @Override
        public long valeurInitiale(Portee p) {
            return 0;
        }

        @Override
        public String formater(Portee p, long rang) {
            return String.format("%s-%d-%03d", p.prefixe(), p.annee(), rang);
        }
    };

    private final AttributionDeNumero<SerieNumero> attribution;

    public Numerotation(SerieNumeroRepository series) {
        this.attribution = new AttributionDeNumero<>(series);
    }

    public String enjeu(UUID directionId) {
        return attribuer("ENJ", directionId);
    }

    public String action(UUID directionId) {
        return attribuer("A", directionId);
    }

    public String analyse(UUID directionId) {
        return attribuer("ANC", directionId);
    }

    /** Rien à sauter : ces références ne se saisissent ni ne s'importent, la série seule les donne. */
    private String attribuer(String prefixe, UUID directionId) {
        return attribution.attribuer(STRATEGIE, new Portee(prefixe, directionId, LocalDate.now().getYear()), numero -> false);
    }
}
