package com.qualiapproche.contexte.job;

import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.entities.ActionEnjeu;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.enumeration.FrequenceSuivi;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.repository.ActionEnjeuRepository;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.service.CircuitDesActions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RondeDesActionsTest {

    private static final LocalDate JOUR = LocalDate.of(2027, 5, 10);

    private final ActionEnjeuRepository depot = mock(ActionEnjeuRepository.class);
    private final EnjeuRepository enjeux = mock(EnjeuRepository.class);
    private final CircuitDesActions circuit = mock(CircuitDesActions.class);
    private final RondeDesActions ronde = new RondeDesActions(depot, enjeux, circuit,
            new TransactionTemplate(mock(PlatformTransactionManager.class)));
    private final Enjeu enjeu = Fiches.evalue(Priorite.MOYENNE);

    private ActionEnjeu action(LocalDate echeance, LocalDate engageeLe) {
        ActionEnjeu a = Fiches.action(enjeu);
        a.setStatut(StatutAction.A_REALISER);
        a.setDateDebutPrevue(engageeLe);
        a.setDateEcheance(echeance);
        a.setEngageeLe(engageeLe);
        a.setFrequenceSuivi(FrequenceSuivi.TRIMESTRIELLE);
        when(depot.findAllByStatutIn(any())).thenReturn(List.of(a));
        when(enjeux.findById(enjeu.getId())).thenReturn(Optional.of(enjeu));
        return a;
    }

    @Test
    @DisplayName("Relancée le lendemain de l'échéance, puis tous les sept jours, qualité en copie passé trente jours (TST-ENJ-107)")
    void retard() {
        ActionEnjeu a = action(JOUR.minusDays(1), JOUR.minusMonths(2));

        ronde.ronde(JOUR);
        ronde.ronde(JOUR);
        ronde.ronde(JOUR.plusDays(6));
        verify(circuit, times(1)).relancer(eq(a), eq(enjeu), any(), eq(false));

        ronde.ronde(JOUR.plusDays(7));
        verify(circuit, times(2)).relancer(eq(a), eq(enjeu), any(), eq(false));
        ronde.ronde(JOUR.plusDays(31));
        verify(circuit).relancer(eq(a), eq(enjeu), any(), eq(true));
    }

    @Test
    @DisplayName("Rappelée à trente et sept jours, même si la ronde du jour dit a manqué")
    void rappels() {
        ActionEnjeu a = action(JOUR.plusDays(30), JOUR.minusDays(5));

        ronde.ronde(JOUR.minusDays(1));
        verify(circuit, never()).rappeler(any(), any(), any());
        ronde.ronde(JOUR.plusDays(2));
        ronde.ronde(JOUR.plusDays(3));
        verify(circuit, times(1)).rappeler(eq(a), eq(enjeu), any());
        ronde.ronde(JOUR.plusDays(23));
        verify(circuit, times(2)).rappeler(eq(a), eq(enjeu), any());
    }

    @Test
    @DisplayName("Chaque point de suivi rappelle l'action une fois")
    void suivi() {
        assertThat(FrequenceSuivi.MENSUELLE.dernierPoint(JOUR, JOUR.plusDays(20))).isNull();
        assertThat(FrequenceSuivi.MENSUELLE.dernierPoint(JOUR, JOUR.plusMonths(2).plusDays(3))).isEqualTo(JOUR.plusMonths(2));
        ActionEnjeu a = action(JOUR.plusYears(1), JOUR.minusMonths(3));

        ronde.ronde(JOUR);
        ronde.ronde(JOUR.plusDays(1));

        verify(circuit, times(1)).rappeler(eq(a), eq(enjeu), any());
    }
}
