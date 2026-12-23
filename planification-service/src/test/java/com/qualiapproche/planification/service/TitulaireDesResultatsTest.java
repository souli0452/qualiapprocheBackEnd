package com.qualiapproche.planification.service;

import com.qualiapproche.planification.client.CircuitClient;
import com.qualiapproche.planification.dto.PiloteChange;
import com.qualiapproche.planification.entities.ResultatMesure;
import com.qualiapproche.planification.enumeration.StatutResultat;
import com.qualiapproche.planification.repository.ResultatMesureRepository;
import feign.FeignException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les résultats en attente de décision suivent le pilote du processus dans le circuit. */
class TitulaireDesResultatsTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID PROCESSUS = UUID.randomUUID();

    private final ResultatMesureRepository depot = mock(ResultatMesureRepository.class);
    private final CircuitClient circuit = mock(CircuitClient.class);
    private final Habilitations habilitations = mock(Habilitations.class);
    private final TitulaireDesResultats titulaires = new TitulaireDesResultats(depot, circuit, habilitations);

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

    @Test
    @DisplayName("Pilote clos sans remplaçant : le porteur unique du rôle reprend les dossiers ; sans personne, le titulaire reste")
    void pilote_clos_sans_remplacant() {
        ResultatMesure enAttente = soumis();
        when(depot.findAllByDirectionIdAndStructureIdAndStatutInOrderByDateSaisieDesc(eq(DIRECTION), eq(PROCESSUS), any()))
                .thenReturn(List.of(enAttente));

        when(habilitations.titulaireConnu(PROCESSUS)).thenReturn(Optional.empty());
        titulaires.surPiloteChange(new PiloteChange(DIRECTION, PROCESSUS, null));
        verify(circuit, never()).designerTitulaire(any(), any());

        when(habilitations.titulaireConnu(PROCESSUS)).thenReturn(Optional.of("porteur"));
        titulaires.surPiloteChange(new PiloteChange(DIRECTION, PROCESSUS, null));
        verify(circuit).designerTitulaire(enAttente.getId(), "porteur");
    }
}
