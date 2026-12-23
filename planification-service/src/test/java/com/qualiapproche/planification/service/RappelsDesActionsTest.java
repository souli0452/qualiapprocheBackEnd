package com.qualiapproche.planification.service;

import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.planification.entities.ActionRisque;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.StatutRisque;
import com.qualiapproche.planification.repository.ActionOpportuniteRepository;
import com.qualiapproche.planification.repository.ActionRisqueRepository;
import com.qualiapproche.planification.repository.OpportuniteRepository;
import com.qualiapproche.planification.repository.RisqueRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RappelsDesActionsTest {

    private static final LocalDate JOUR = LocalDate.of(2027, 5, 10);

    private final ActionRisqueRepository actions = mock(ActionRisqueRepository.class);
    private final RisqueRepository risques = mock(RisqueRepository.class);
    private final CircuitDesActions circuit = mock(CircuitDesActions.class);
    private final RappelsDesActions rappels = new RappelsDesActions(actions, mock(ActionOpportuniteRepository.class), risques,
            mock(OpportuniteRepository.class), circuit);

    private ActionRisque action(LocalDate echeance) {
        Risque risque = Risque.builder().reference("R-2026-001").intitule("Rupture").statut(StatutRisque.EN_TRAITEMENT).build();
        risque.setId(UUID.randomUUID());
        when(risques.findById(risque.getId())).thenReturn(Optional.of(risque));
        ActionRisque a = new ActionRisque();
        a.setRisqueId(risque.getId());
        a.setStatut(StatutAction.A_REALISER);
        a.setEngageeLe(JOUR.minusMonths(1));
        a.setDateEcheance(echeance);
        return a;
    }

    @Test
    @DisplayName("Rappelée une fois par seuil, puis relancée tous les sept jours de retard")
    void rappels_et_relances() {
        ActionRisque a = action(JOUR.plusDays(30));

        rappels.examiner(a, JOUR);
        rappels.examiner(a, JOUR.plusDays(1));
        verify(circuit, times(1)).rappeler(eq(a), any(), any());
        rappels.examiner(a, JOUR.plusDays(24));
        verify(circuit, times(2)).rappeler(eq(a), any(), any());

        rappels.examiner(a, JOUR.plusDays(31));
        rappels.examiner(a, JOUR.plusDays(33));
        rappels.examiner(a, JOUR.plusDays(38));
        verify(circuit, times(2)).relancer(eq(a), any(), any(), eq(false));
        verify(actions, times(4)).save(a);
    }
}
