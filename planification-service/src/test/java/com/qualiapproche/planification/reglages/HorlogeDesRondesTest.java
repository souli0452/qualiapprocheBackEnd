package com.qualiapproche.planification.reglages;

import com.qualiapproche.planification.opportunite.RondeDesReexamens;
import com.qualiapproche.planification.remontee.RondeDesQualifications;
import com.qualiapproche.planification.risque.RelancesDesDelaisDeTraitement;
import com.qualiapproche.planification.risque.RondeDesRevues;
import com.qualiapproche.planification.surveillance.RondeDesMesures;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Chaque ronde suit son propre réglage, sous verrou. */
class HorlogeDesRondesTest {

    /** Coupées par configuration : seules les heures réglées déclenchent. */
    private static final String COUPEE = "-";

    private final ReglagesOrganisation reglages = mock(ReglagesOrganisation.class);
    private final RelancesDesDelaisDeTraitement delais = mock(RelancesDesDelaisDeTraitement.class);
    private final RondeDesRevues revues = mock(RondeDesRevues.class);
    private final RondeDesReexamens reexamens = mock(RondeDesReexamens.class);
    private final RondeDesMesures mesures = mock(RondeDesMesures.class);
    private final RondeDesQualifications qualifications = mock(RondeDesQualifications.class);
    private HorlogeDesRondes horloge;

    @BeforeEach
    void setUp() {
        horloge = new HorlogeDesRondes(reglages, delais, revues, reexamens, mesures, qualifications,
                COUPEE, COUPEE, COUPEE, COUPEE, COUPEE);
        horloge.battre(demainA(0, 0));
    }

    private static Instant demainA(int heure, int minute) {
        return LocalDate.now().plusDays(1).atTime(LocalTime.of(heure, minute)).atZone(ZoneId.systemDefault()).toInstant();
    }

    @Test
    @DisplayName("Chaque clé commande sa ronde, et elle seule")
    void uneCleParRonde() {
        when(reglages.valeur("RISQUES_DELAIS_HEURE")).thenReturn("08:01");
        when(reglages.valeur("RISQUES_REVUES_HEURE")).thenReturn("08:02");
        when(reglages.valeur("OPPORTUNITES_REEXAMENS_HEURE")).thenReturn("08:03");
        when(reglages.valeur("RISQUES_MESURES_HEURE")).thenReturn("08:04");
        when(reglages.valeur("REMONTEES_HORS_DELAI_HEURE")).thenReturn("08:05");

        horloge.battre(demainA(8, 1));
        verify(delais).ronde();
        verifyNoInteractions(revues);
        horloge.battre(demainA(8, 2));
        verify(revues).ronde();
        verifyNoInteractions(reexamens);
        horloge.battre(demainA(8, 3));
        verify(reexamens).ronde();
        verifyNoInteractions(mesures);
        horloge.battre(demainA(8, 4));
        verify(mesures).ronde();
        verifyNoInteractions(qualifications);
        horloge.battre(demainA(8, 5));
        verify(qualifications).alerterLesRetards();
        verify(delais, times(1)).ronde();
    }

    @Test
    @DisplayName("Une ronde en échec ne prive pas les suivantes de leur passage")
    void echecIsole() {
        when(reglages.valeur("RISQUES_DELAIS_HEURE")).thenReturn("08:00");
        when(reglages.valeur("RISQUES_REVUES_HEURE")).thenReturn("08:00");
        doThrow(new IllegalStateException("base indisponible")).when(delais).ronde();

        horloge.battre(demainA(8, 0));

        verify(revues).ronde();
    }

    @Test
    @DisplayName("Toutes les rondes sont verrouillées, chacune sous son nom")
    void rondesVerrouillees() throws NoSuchMethodException {
        assertThat(java.util.List.of(
                verrou(RelancesDesDelaisDeTraitement.class, "ronde"), verrou(RondeDesRevues.class, "ronde"),
                verrou(RondeDesReexamens.class, "ronde"), verrou(RondeDesMesures.class, "ronde"),
                verrou(RondeDesQualifications.class, "alerterLesRetards"))).doesNotHaveDuplicates().hasSize(5);
    }

    private static String verrou(Class<?> ronde, String methode) throws NoSuchMethodException {
        return ronde.getMethod(methode).getAnnotation(SchedulerLock.class).name();
    }
}
