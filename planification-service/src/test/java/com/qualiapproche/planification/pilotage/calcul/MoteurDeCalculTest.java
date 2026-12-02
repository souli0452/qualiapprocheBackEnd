package com.qualiapproche.planification.pilotage.calcul;

import com.qualiapproche.planification.pilotage.alerte.MoteurDAlertes;
import com.qualiapproche.planification.pilotage.exercice.ExerciceRepository;
import com.qualiapproche.planification.pilotage.indicateur.FrequenceMesure;
import com.qualiapproche.planification.pilotage.indicateur.Indicateur;
import com.qualiapproche.planification.pilotage.indicateur.IndicateurRepository;
import com.qualiapproche.planification.pilotage.indicateur.PeriodeMesure;
import com.qualiapproche.planification.pilotage.indicateur.PeriodeMesureRepository;
import com.qualiapproche.planification.pilotage.indicateur.SensPerformance;
import com.qualiapproche.planification.pilotage.objectif.ObjectifRepository;
import com.qualiapproche.planification.pilotage.parametrage.CodesPilotage;
import com.qualiapproche.planification.pilotage.reglages.ReglagesPilotageRepository;
import com.qualiapproche.planification.pilotage.resultat.ResultatMesure;
import com.qualiapproche.planification.pilotage.resultat.ResultatMesureRepository;
import com.qualiapproche.planification.pilotage.resultat.StatutResultat;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Le moteur (UC-23) : une évaluation par période validée, dans la direction de l'indicateur — même sans jeton. */
class MoteurDeCalculTest {

    private final IndicateurRepository indicateurs = mock(IndicateurRepository.class);
    private final PeriodeMesureRepository periodes = mock(PeriodeMesureRepository.class);
    private final ResultatMesureRepository resultats = mock(ResultatMesureRepository.class);
    private final EvaluationIndicateurRepository evaluations = mock(EvaluationIndicateurRepository.class);
    private final ReglagesPilotageRepository reglages = mock(ReglagesPilotageRepository.class);
    private final MoteurDeCalcul moteur = new MoteurDeCalcul(indicateurs, mock(ObjectifRepository.class),
            mock(ExerciceRepository.class), periodes, resultats, evaluations, mock(EvaluationObjectifRepository.class),
            mock(InstantanePerformanceRepository.class), reglages, mock(SituationDuProcessus.class),
            mock(MoteurDAlertes.class));

    private static PeriodeMesure periode(UUID indicateurId, int mois) {
        PeriodeMesure p = PeriodeMesure.builder().indicateurId(indicateurId).dateDebut(LocalDate.of(2026, mois, 1))
                .dateFin(LocalDate.of(2026, mois, 1).plusMonths(1).minusDays(1)).build();
        p.setId(UUID.randomUUID());
        return p;
    }

    @Test
    @DisplayName("Seules les périodes validées sont évaluées, dans l'ordre, avec la direction de l'indicateur")
    @SuppressWarnings("unchecked")
    void evaluer() {
        UUID direction = UUID.randomUUID();
        Indicateur indicateur = Indicateur.builder().objectifId(UUID.randomUUID()).structureId(UUID.randomUUID())
                .sens(SensPerformance.MAXIMISER).frequence(FrequenceMesure.MENSUELLE)
                .cible(new BigDecimal("98")).seuilCritique(new BigDecimal("95")).build();
        indicateur.setId(UUID.randomUUID());
        indicateur.setDirectionId(direction);
        PeriodeMesure janvier = periode(indicateur.getId(), 1);
        PeriodeMesure fevrier = periode(indicateur.getId(), 2);
        PeriodeMesure mars = periode(indicateur.getId(), 3);
        when(indicateurs.findById(indicateur.getId())).thenReturn(Optional.of(indicateur));
        when(reglages.findByDirectionId(direction)).thenReturn(Optional.empty());
        when(periodes.findAllByIndicateurIdOrderByDateDebutAsc(indicateur.getId())).thenReturn(List.of(janvier, fevrier, mars));
        when(resultats.findAllByIndicateurIdInAndStatutIn(any(), any())).thenReturn(List.of(
                ResultatMesure.builder().periodeMesureId(janvier.getId()).valeur(new BigDecimal("99")).statut(StatutResultat.VALIDE).build(),
                ResultatMesure.builder().periodeMesureId(mars.getId()).valeur(new BigDecimal("90")).statut(StatutResultat.VALIDE).build()));

        moteur.recalculerIndicateur(indicateur.getId());

        verify(evaluations).supprimerDeLIndicateur(indicateur.getId());
        ArgumentCaptor<List<EvaluationIndicateur>> lignes = ArgumentCaptor.forClass(List.class);
        verify(evaluations).saveAll(lignes.capture());
        assertThat(lignes.getValue()).extracting(EvaluationIndicateur::getPeriodeMesureId)
                .containsExactly(janvier.getId(), mars.getId());
        assertThat(lignes.getValue()).extracting(EvaluationIndicateur::getStatut)
                .containsExactly(CodesPilotage.ATTEINT, CodesPilotage.NON_ATTEINT);
        assertThat(lignes.getValue().get(1).getTendance()).isEqualTo(Tendance.BAISSE);
        assertThat(lignes.getValue()).allSatisfy(l -> assertThat(l.getDirectionId()).isEqualTo(direction));
    }
}
