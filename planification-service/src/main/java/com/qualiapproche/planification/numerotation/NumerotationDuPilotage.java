package com.qualiapproche.planification.numerotation;

import com.qualiapproche.common.serie.AttributionDeNumero;
import com.qualiapproche.common.serie.StrategieDeSerie;
import com.qualiapproche.planification.entities.SerieNumero;
import com.qualiapproche.planification.repository.IndicateurRepository;
import com.qualiapproche.planification.repository.ObjectifRepository;
import com.qualiapproche.planification.repository.SerieNumeroRepository;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.UUID;

/**
 * Les codes des objectifs et des indicateurs : {@code OBJ-<SIGLE>-nn} et {@code IND-<SIGLE>-nn},
 * une série par processus. Attribués dans la transaction de création, sous verrou : deux créations
 * simultanées ne reçoivent pas le même code.
 */
@Component
public class NumerotationDuPilotage {

    /** Le processus, son sigle (pour l'affichage) et sa direction (portée de l'unicité). */
    public record Contexte(String prefixe, UUID structureId, String sigle, UUID directionId) {
    }

    private final AttributionDeNumero<SerieNumero> attribution;
    private final ObjectifRepository objectifs;
    private final IndicateurRepository indicateurs;

    public NumerotationDuPilotage(SerieNumeroRepository series, ObjectifRepository objectifs,
                                  IndicateurRepository indicateurs) {
        this.attribution = new AttributionDeNumero<>(series);
        this.objectifs = objectifs;
        this.indicateurs = indicateurs;
    }

    public String objectif(UUID structureId, String sigle, UUID directionId) {
        return attribution.attribuer(STRATEGIE, new Contexte("OBJ", structureId, sigle, directionId),
                code -> objectifs.existsByDirectionIdAndCode(directionId, code));
    }

    public String indicateur(UUID structureId, String sigle, UUID directionId) {
        return attribution.attribuer(STRATEGIE, new Contexte("IND", structureId, sigle, directionId),
                code -> indicateurs.existsByDirectionIdAndCode(directionId, code));
    }

    static final StrategieDeSerie<Contexte> STRATEGIE = new StrategieDeSerie<>() {

        @Override
        public String cle(Contexte c) {
            return c.prefixe() + "|" + c.structureId();
        }

        @Override
        public long valeurInitiale(Contexte c) {
            return 0;
        }

        /** Deux chiffres au moins, comme dans la maquette (OBJ-GSI-01) ; le sigle sans espace. */
        @Override
        public String formater(Contexte c, long rang) {
            String sigle = c.sigle() == null || c.sigle().isBlank() ? "PRO"
                    : c.sigle().strip().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_");
            String code = String.format("%s-%s-%02d", c.prefixe(), sigle, rang);
            return code.length() <= 30 ? code : c.prefixe() + "-" + sigle.substring(0, 30 - 8) + String.format("-%02d", rang);
        }
    };
}
