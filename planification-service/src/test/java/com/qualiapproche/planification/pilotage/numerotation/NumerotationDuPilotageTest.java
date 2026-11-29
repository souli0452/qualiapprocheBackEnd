package com.qualiapproche.planification.pilotage.numerotation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Les codes des objectifs et indicateurs : OBJ-GSI-01, une série par processus. */
class NumerotationDuPilotageTest {

    private static NumerotationDuPilotage.Contexte contexte(String prefixe, String sigle) {
        return new NumerotationDuPilotage.Contexte(prefixe, UUID.randomUUID(), sigle, UUID.randomUUID());
    }

    @Test
    @DisplayName("Le code reprend le sigle du processus, sur deux chiffres au moins")
    void le_code_reprend_le_sigle() {
        assertThat(NumerotationDuPilotage.STRATEGIE.formater(contexte("OBJ", "gsi"), 1)).isEqualTo("OBJ-GSI-01");
        assertThat(NumerotationDuPilotage.STRATEGIE.formater(contexte("IND", "Achats & Log"), 12)).isEqualTo("IND-ACHATS_LOG-12");
        assertThat(NumerotationDuPilotage.STRATEGIE.formater(contexte("IND", null), 3)).isEqualTo("IND-PRO-03");
    }

    @Test
    @DisplayName("Un sigle trop long est coupé : le code tient en 30 caractères")
    void le_code_tient_en_trente_caracteres() {
        assertThat(NumerotationDuPilotage.STRATEGIE.formater(contexte("OBJ", "DIRECTION DES SYSTEMES D INFORMATION"), 105))
                .hasSizeLessThanOrEqualTo(30).startsWith("OBJ-DIRECTION").endsWith("-105");
    }

    @Test
    @DisplayName("Objectifs et indicateurs d'un processus ont chacun leur série")
    void une_serie_par_prefixe_et_par_processus() {
        UUID processus = UUID.randomUUID();
        String objectifs = NumerotationDuPilotage.STRATEGIE.cle(new NumerotationDuPilotage.Contexte("OBJ", processus, "GSI", null));
        String indicateurs = NumerotationDuPilotage.STRATEGIE.cle(new NumerotationDuPilotage.Contexte("IND", processus, "GSI", null));
        assertThat(objectifs).isNotEqualTo(indicateurs).contains(processus.toString());
    }
}
