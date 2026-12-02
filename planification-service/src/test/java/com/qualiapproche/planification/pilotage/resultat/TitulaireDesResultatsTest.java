package com.qualiapproche.planification.pilotage.resultat;

import com.qualiapproche.planification.pilotage.habilitation.PiloteChange;
import feign.FeignException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les résultats en attente de décision suivent le pilote du processus dans le circuit. */
class TitulaireDesResultatsTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID PROCESSUS = UUID.randomUUID();

    private final ResultatMesureRepository depot = mock(ResultatMesureRepository.class);
    private final CircuitClient circuit = mock(CircuitClient.class);
    private final TitulaireDesResultats titulaires = new TitulaireDesResultats(depot, circuit);

    private static ResultatMesure soumis() {
        ResultatMesure r = ResultatMesure.builder().structureId(PROCESSUS).statut(StatutResultat.SOUMIS).build();
        r.setId(UUID.randomUUID());
        return r;
    }

    @Test
    @DisplayName("Chaque résultat soumis du processus reçoit le nouveau pilote pour titulaire ; un refus n'arrête pas les autres")
    void reporter() {
        ResultatMesure premier = soumis();
        ResultatMesure second = soumis();
        when(depot.findAllByDirectionIdAndStructureIdAndStatutInOrderByDateSaisieDesc(eq(DIRECTION), eq(PROCESSUS), any()))
                .thenReturn(List.of(premier, second));
        doThrow(mock(FeignException.ServiceUnavailable.class)).when(circuit).designerTitulaire(premier.getId(), "awa");

        titulaires.surPiloteChange(new PiloteChange(DIRECTION, PROCESSUS, "awa"));

        verify(circuit).designerTitulaire(premier.getId(), "awa");
        verify(circuit).designerTitulaire(second.getId(), "awa");
    }

    @Test
    @DisplayName("Le circuit injoignable : le report se dit manqué, sans lever d'erreur")
    void circuit_injoignable() {
        UUID id = UUID.randomUUID();
        doThrow(mock(FeignException.ServiceUnavailable.class)).when(circuit).designerTitulaire(id, "awa");

        assertThat(titulaires.designer(id, "awa")).isFalse();
    }
}
