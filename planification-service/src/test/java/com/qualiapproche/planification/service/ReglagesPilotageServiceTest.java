package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.dto.ReglagesPilotageDto;
import com.qualiapproche.planification.entities.ReglagesPilotage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Les règles de la page « Paramétrage du pilotage » (UC-18, exception 3a). */
class ReglagesPilotageServiceTest {

    private static ReglagesPilotageDto reglages(int vert, int orange, int delai, BigDecimal tendance, int alertes) {
        return new ReglagesPilotageDto(vert, orange, 50, delai, tendance, alertes);
    }

    @Test
    @DisplayName("Les réglages livrés sont valides")
    void les_reglages_livres_sont_valides() {
        assertThatCode(() -> ReglagesPilotageService.verifier(ReglagesPilotageDto.de(ReglagesPilotage.parDefaut())))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Un seuil vert inférieur ou égal au seuil orange est refusé")
    void le_vert_doit_depasser_l_orange() {
        assertThatThrownBy(() -> ReglagesPilotageService.verifier(reglages(50, 50, 5, BigDecimal.ONE, 6)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("seuil vert");
        assertThatThrownBy(() -> ReglagesPilotageService.verifier(reglages(40, 60, 5, BigDecimal.ONE, 6)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Une valeur négative ou hors pourcentage est refusée")
    void les_valeurs_negatives_sont_refusees() {
        assertThatThrownBy(() -> ReglagesPilotageService.verifier(reglages(75, 50, -1, BigDecimal.ONE, 6)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ReglagesPilotageService.verifier(reglages(120, 50, 5, BigDecimal.ONE, 6)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ReglagesPilotageService.verifier(reglages(75, 50, 5, new BigDecimal("-0.1"), 6)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ReglagesPilotageService.verifier(reglages(75, 50, 5, null, 6)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ReglagesPilotageService.verifier(reglages(75, 50, 5, BigDecimal.ONE, 0)))
                .isInstanceOf(BusinessException.class);
    }
}
