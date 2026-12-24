package com.qualiapproche.contexte.service;

import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.entities.ActionEnjeu;
import com.qualiapproche.contexte.entities.ConfigurationEnjeux;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.repository.ActionEnjeuRepository;
import com.qualiapproche.contexte.repository.ConfigurationRepository;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.repository.PlanTraitementRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RecapitulatifServiceTest {

    private static final LocalDate JOUR = LocalDate.of(2027, 4, 12);

    private final ConfigurationRepository configurations = mock(ConfigurationRepository.class);
    private final EnjeuRepository enjeux = mock(EnjeuRepository.class);
    private final ActionEnjeuRepository actions = mock(ActionEnjeuRepository.class);
    private final CourrielsDuContexte courriels = mock(CourrielsDuContexte.class);
    private final RecapitulatifService service = new RecapitulatifService(configurations, enjeux, actions,
            mock(PlanTraitementRepository.class), courriels);
    private final ConfigurationEnjeux reglages = Fiches.reglages();

    @Test
    @DisplayName("Chacun reçoit ce qui l'attend, le responsable qualité ce qui est à valider, une seule fois par jour")
    void envoi() {
        reglages.setRecapitulatifQuotidien(true);
        when(configurations.findByDirectionId(Fiches.DIRECTION)).thenReturn(Optional.of(reglages));
        Enjeu aEvaluer = Fiches.complete(StatutEnjeu.EN_EVALUATION);
        Enjeu aValider = Fiches.complete(StatutEnjeu.A_VALIDER);
        aValider.setReference("ENJ-2026-002");
        when(enjeux.findAllByDirectionIdAndArchiveFalseAndStatutNotOrderByReference(any(), any())).thenReturn(List.of(aEvaluer, aValider));
        ActionEnjeu enRetard = Fiches.action(aEvaluer);
        enRetard.setNumero("A-2027-001");
        enRetard.setStatut(StatutAction.A_REALISER);
        enRetard.setDateEcheance(JOUR.minusDays(1));
        when(actions.findAllByDirectionIdAndStatutIn(any(), any())).thenReturn(List.of(enRetard));

        service.envoyer(Fiches.DIRECTION, JOUR);
        service.envoyer(Fiches.DIRECTION, JOUR);

        verify(courriels).demander(any(), any(), any(), eq("@RESPONSABLE"), any(),
                eq(Map.of("aEvaluer", "ENJ-2026-001", "responsableId", "responsable")));
        verify(courriels).demander(any(), any(), any(), eq("@RESPONSABLE"), any(),
                eq(Map.of("actionsEnRetard", "A-2027-001", "responsableId", enRetard.getResponsableId().toString())));
        verify(courriels).demander(any(), any(), any(), eq("RESPONSABLE_QUALITE"), any(), eq(Map.of("aValider", "ENJ-2026-002")));
        verify(courriels, times(3)).demander(any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Sans l'option, rien ne part")
    void eteint() {
        when(configurations.findByDirectionId(Fiches.DIRECTION)).thenReturn(Optional.of(reglages));

        service.envoyer(Fiches.DIRECTION, JOUR);

        verify(courriels, never()).demander(any(), any(), any(), any(), any(), any());
    }
}
