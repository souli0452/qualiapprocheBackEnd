package com.qualiapproche.contexte.numerotation;

import com.qualiapproche.common.serie.AttributionDeNumero;
import com.qualiapproche.common.serie.StrategieDeSerie;
import com.qualiapproche.contexte.entities.SerieNumero;
import com.qualiapproche.contexte.repository.SerieNumeroRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Les références du service — enjeux et parties intéressées — {@code ENJ-AAAA-NNN}, {@code ANC-AAAA-NNN}, {@code A-AAAA-NNN},
 * {@code REV-ENJ-AAAA-NNN}, {@code CLIM-AAAA-NN}, {@code SRD-AAAA-NN},
 * {@code PI-AAAA-NNN}, {@code EXI-AAAA-NNN}… —, sur une série annuelle propre
 * à chaque direction (RG-ENJ-001, 002). Un numéro attribué ne revient jamais.
 */
@Component
public class Numerotation {

    private static final int DEUX_CHIFFRES = 2;
    private static final int TROIS_CHIFFRES = 3;

    private record Portee(String prefixe, int chiffres, UUID directionId, int annee) {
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
            return String.format("%s-%d-%0" + p.chiffres() + "d", p.prefixe(), p.annee(), rang);
        }
    };

    private final AttributionDeNumero<SerieNumero> attribution;

    public Numerotation(SerieNumeroRepository series) {
        this.attribution = new AttributionDeNumero<>(series);
    }

    public String enjeu(UUID directionId) {
        return attribuer("ENJ", TROIS_CHIFFRES, directionId);
    }

    public String action(UUID directionId) {
        return attribuer("A", TROIS_CHIFFRES, directionId);
    }

    public String analyse(UUID directionId) {
        return attribuer("ANC", TROIS_CHIFFRES, directionId);
    }

    public String revue(UUID directionId) {
        return attribuer("REV-ENJ", TROIS_CHIFFRES, directionId);
    }

    public String climat(UUID directionId) {
        return attribuer("CLIM", DEUX_CHIFFRES, directionId);
    }

    public String synthese(UUID directionId) {
        return attribuer("SRD", DEUX_CHIFFRES, directionId);
    }

    public String partieInteressee(UUID directionId) {
        return attribuer("PI", TROIS_CHIFFRES, directionId);
    }

    public String exigence(UUID directionId) {
        return attribuer("EXI", TROIS_CHIFFRES, directionId);
    }

    public String revuePartieInteressee(UUID directionId) {
        return attribuer("REV-PI", TROIS_CHIFFRES, directionId);
    }

    public String conflit(UUID directionId) {
        return attribuer("CONF", TROIS_CHIFFRES, directionId);
    }

    public String releveEcoute(UUID directionId) {
        return attribuer("REL-PI", TROIS_CHIFFRES, directionId);
    }

    public String campagneDeRevue(UUID directionId) {
        return attribuer("CAMP-PI", TROIS_CHIFFRES, directionId);
    }

    public String actionProposee(UUID directionId) {
        return attribuer("ACT-PI", TROIS_CHIFFRES, directionId);
    }

    /** Rien à sauter : ces références ne se saisissent ni ne s'importent, la série seule les donne. */
    private String attribuer(String prefixe, int chiffres, UUID directionId) {
        return attribution.attribuer(STRATEGIE, new Portee(prefixe, chiffres, directionId, LocalDate.now().getYear()),
                numero -> false);
    }
}
