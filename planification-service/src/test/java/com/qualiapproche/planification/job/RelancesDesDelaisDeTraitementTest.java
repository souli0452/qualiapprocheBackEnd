package com.qualiapproche.planification.job;

import com.qualiapproche.common.enumeration.GraviteNotification;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.StatutRisque;
import com.qualiapproche.planification.repository.RisqueRepository;
import com.qualiapproche.planification.service.Cloche;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Les relances du responsable quand le délai de traitement du risque est atteint ou dépassé. */
class RelancesDesDelaisDeTraitementTest {

    private static final LocalDate JOUR = LocalDate.of(2026, 12, 17);
    private static final UUID PROCESSUS = UUID.randomUUID();

    private final RisqueRepository depot = mock(RisqueRepository.class);
    private final Cloche cloche = mock(Cloche.class);
    private final RelancesDesDelaisDeTraitement relances = new RelancesDesDelaisDeTraitement(depot, cloche);

    private Risque risque(LocalDate echeance, String responsable) {
        Risque risque = Risque.builder().reference("R-2026-001").intitule("Rupture").processusId(PROCESSUS)
                .statut(StatutRisque.EN_TRAITEMENT).responsableId(responsable).dateEcheanceTraitement(echeance).build();
        risque.setId(UUID.randomUUID());
        return risque;
    }

    private void seuls(Risque... risques) {
        when(depot.findAllByStatutAndArchiveFalseAndDateEcheanceTraitementLessThanEqual(StatutRisque.EN_TRAITEMENT, JOUR))
                .thenReturn(List.of(risques));
    }

    @Test
    @DisplayName("Le jour J, le responsable reçoit une ligne d'attention propre à cette échéance")
    void le_jour_j() {
        Risque risque = risque(JOUR, "responsable-1");
        seuls(risque);

        relances.ronde(JOUR);

        verify(cloche).sonner(Cloche.Source.RISQUE, "responsable-1", RelancesDesDelaisDeTraitement.CODE + ":" + risque.getId() + ":" + JOUR,
                RelancesDesDelaisDeTraitement.CODE, "Délai de traitement — R-2026-001",
                "Le traitement du risque R-2026-001 arrive à échéance aujourd'hui.", PROCESSUS,
                risque.getId().toString(), "RISQUE", GraviteNotification.ATTENTION);
    }

    @Test
    @DisplayName("Après l'échéance, la même ligne compte les jours de retard et devient urgente")
    void en_retard() {
        Risque risque = risque(JOUR.minusDays(3), "responsable-1");
        seuls(risque);

        relances.ronde(JOUR);

        verify(cloche).sonner(Cloche.Source.RISQUE, "responsable-1",
                RelancesDesDelaisDeTraitement.CODE + ":" + risque.getId() + ":" + JOUR.minusDays(3),
                RelancesDesDelaisDeTraitement.CODE, "Délai de traitement — R-2026-001",
                "Le traitement du risque R-2026-001 dépasse son échéance de 3 jours.", PROCESSUS,
                risque.getId().toString(), "RISQUE", GraviteNotification.URGENT);
    }

    @Test
    @DisplayName("Sans responsable nommé, personne n'est relancé")
    void sans_responsable() {
        seuls(risque(JOUR, null), risque(JOUR, "  "));

        relances.ronde(JOUR);

        verifyNoInteractions(cloche);
    }
}
