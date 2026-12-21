package com.qualiapproche.planification.risque;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.surveillance.ReouvertureRisqueDemandee;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** La réévaluation demandée depuis une alerte atteint le registre. */
class ReouverturesSurAlerteTest {

    private final RisqueService risques = mock(RisqueService.class);
    private final ReouverturesSurAlerte ecoute = new ReouverturesSurAlerte(risques);

    @Test
    @DisplayName("La demande est confiée au registre avec le risque et le motif de l'alerte")
    void demande_transmise() {
        UUID risque = UUID.randomUUID();

        ecoute.surDemande(new ReouvertureRisqueDemandee(UUID.randomUUID(), risque, UUID.randomUUID(), "Alerte KRI"));

        verify(risques).rouvrirSurAlerte(risque, "Alerte KRI");
    }

    @Test
    @DisplayName("Un refus remonte à la demande, qui est annulée : l'alerte reste ouverte")
    void refus_propage() {
        UUID risque = UUID.randomUUID();
        when(risques.rouvrirSurAlerte(risque, "Alerte"))
                .thenThrow(new BusinessException("Moteur injoignable", HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> ecoute.surDemande(
                new ReouvertureRisqueDemandee(UUID.randomUUID(), risque, UUID.randomUUID(), "Alerte")))
                .isInstanceOf(BusinessException.class);
    }
}
