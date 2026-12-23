package com.qualiapproche.workflow.config;

import com.qualiapproche.workflow.service.ReglagesOrganisation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** L'activation et l'heure des relances : le réglage de l'organisation, sinon la configuration. */
class HorlogeDesRelancesTest {

    private static final Instant DEMAIN = Instant.now().truncatedTo(ChronoUnit.DAYS).plus(Duration.ofDays(1));

    private final PlanificateurRelancesWorkflow planificateur = mock(PlanificateurRelancesWorkflow.class);
    private final ReglagesOrganisation reglages = mock(ReglagesOrganisation.class);

    /** Une horloge amenée à demain minuit, pour que l'heure du test ne compte pas. */
    private HorlogeDesRelances horloge(boolean actifParDefaut) {
        HorlogeDesRelances horloge = new HorlogeDesRelances(planificateur, reglages, actifParDefaut, "0 0 0 1 1 *", "UTC");
        horloge.battre(DEMAIN);
        org.mockito.Mockito.clearInvocations(planificateur);
        when(reglages.valeur("WORKFLOW_RELANCES_HEURE")).thenReturn("08:30");
        return horloge;
    }

    private static Instant a(int heure, int minute) {
        return DEMAIN.atZone(ZoneOffset.UTC).with(LocalTime.of(heure, minute)).toInstant();
    }

    @Test
    @DisplayName("Les relances partent à l'heure réglée, une fois")
    void heureReglee() {
        HorlogeDesRelances horloge = horloge(true);

        horloge.battre(a(8, 29));
        verify(planificateur, never()).relancerLesEtapesEnRetard();
        horloge.battre(a(8, 30));
        horloge.battre(a(8, 31));
        verify(planificateur, times(1)).relancerLesEtapesEnRetard();
    }

    @Test
    @DisplayName("NON coupe les relances ; les rallumer ensuite ne rattrape pas le passage du matin")
    void coupees() {
        when(reglages.valeur("WORKFLOW_RELANCES_ACTIF")).thenReturn("NON");
        HorlogeDesRelances horloge = horloge(true);
        horloge.battre(a(8, 30));

        when(reglages.valeur("WORKFLOW_RELANCES_ACTIF")).thenReturn("OUI");
        horloge.battre(a(12, 0));
        verify(planificateur, never()).relancerLesEtapesEnRetard();
    }

    @Test
    @DisplayName("Réglage vide : des relances coupées par configuration le restent, OUI les rallume")
    void configurationEnRepli() {
        horloge(false).battre(a(8, 30));
        verify(planificateur, never()).relancerLesEtapesEnRetard();

        when(reglages.valeur("WORKFLOW_RELANCES_ACTIF")).thenReturn("OUI");
        horloge(false).battre(a(8, 30));
        verify(planificateur, times(1)).relancerLesEtapesEnRetard();
    }

    @Test
    @DisplayName("L'heure se lit dans le fuseau réglé")
    void fuseauRegle() {
        when(reglages.valeur("WORKFLOW_RELANCES_FUSEAU")).thenReturn("Etc/GMT-2");
        HorlogeDesRelances horloge = horloge(true);

        horloge.battre(a(6, 30));
        verify(planificateur, times(1)).relancerLesEtapesEnRetard();
    }
}
