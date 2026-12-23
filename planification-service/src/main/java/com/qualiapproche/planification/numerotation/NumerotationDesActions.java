package com.qualiapproche.planification.numerotation;

import com.qualiapproche.common.serie.AttributionDeNumero;
import com.qualiapproche.common.serie.StrategieDeSerie;
import com.qualiapproche.planification.entities.SerieNumero;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.repository.ActionDuRegistreRepository;
import com.qualiapproche.planification.repository.ActionOpportuniteRepository;
import com.qualiapproche.planification.repository.ActionRisqueRepository;
import com.qualiapproche.planification.repository.SerieNumeroRepository;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Les numéros des actions : {@code AR-AAAA-NNN} pour un risque, {@code AO-AAAA-NNN} pour une opportunité. */
@Component
public class NumerotationDesActions {

    record Contexte(String prefixe, UUID directionId, int annee) {
    }

    private final AttributionDeNumero<SerieNumero> attribution;
    private final ActionRisqueRepository actionsDeRisque;
    private final ActionOpportuniteRepository actionsDOpportunite;

    public NumerotationDesActions(SerieNumeroRepository series, ActionRisqueRepository actionsDeRisque,
                                  ActionOpportuniteRepository actionsDOpportunite) {
        this.attribution = new AttributionDeNumero<>(series);
        this.actionsDeRisque = actionsDeRisque;
        this.actionsDOpportunite = actionsDOpportunite;
    }

    public String action(TypeElementRO type, UUID directionId, int annee) {
        boolean risque = type == TypeElementRO.RISQUE;
        ActionDuRegistreRepository<?> depot = risque ? actionsDeRisque : actionsDOpportunite;
        return attribution.attribuer(STRATEGIE, new Contexte(risque ? "AR" : "AO", directionId, annee),
                numero -> depot.existsByDirectionIdAndNumero(directionId, numero));
    }

    static final StrategieDeSerie<Contexte> STRATEGIE = new StrategieDeSerie<>() {

        @Override
        public String cle(Contexte c) {
            return c.prefixe() + "|" + c.directionId() + "|" + c.annee();
        }

        @Override
        public long valeurInitiale(Contexte c) {
            return 0;
        }

        @Override
        public String formater(Contexte c, long rang) {
            return String.format("%s-%d-%03d", c.prefixe(), c.annee(), rang);
        }
    };
}
