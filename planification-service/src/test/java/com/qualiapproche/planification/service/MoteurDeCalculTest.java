package com.qualiapproche.planification.service;

import com.qualiapproche.planification.entities.EvaluationIndicateur;
import com.qualiapproche.planification.entities.Exercice;
import com.qualiapproche.planification.entities.Indicateur;
import com.qualiapproche.planification.entities.Objectif;
import com.qualiapproche.planification.entities.PeriodeMesure;
import com.qualiapproche.planification.entities.ResultatMesure;
import com.qualiapproche.planification.enumeration.FrequenceMesure;
import com.qualiapproche.planification.enumeration.SensPerformance;
import com.qualiapproche.planification.enumeration.StatutExercice;
import com.qualiapproche.planification.enumeration.StatutResultat;
import com.qualiapproche.planification.enumeration.Tendance;
import com.qualiapproche.planification.repository.EvaluationIndicateurRepository;
import com.qualiapproche.planification.repository.EvaluationObjectifRepository;
import com.qualiapproche.planification.repository.ExerciceRepository;
import com.qualiapproche.planification.repository.IndicateurRepository;
import com.qualiapproche.planification.repository.InstantanePerformanceRepository;
import com.qualiapproche.planification.repository.ObjectifRepository;
import com.qualiapproche.planification.repository.PeriodeMesureRepository;
import com.qualiapproche.planification.repository.ReglagesPilotageRepository;
import com.qualiapproche.planification.repository.ResultatMesureRepository;
import com.qualiapproche.planification.utils.CodesPilotage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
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
    private final ObjectifRepository objectifs = mock(ObjectifRepository.class);
    private final ExerciceRepository exercices = mock(ExerciceRepository.class);
    private final EvaluationObjectifRepository evaluationsObjectifs = mock(EvaluationObjectifRepository.class);
    private final SituationDuProcessus situation = mock(SituationDuProcessus.class);
    private final VerrouDuProcessus verrou = mock(VerrouDuProcessus.class);
    private final MoteurDeCalcul moteur = new MoteurDeCalcul(indicateurs, objectifs, exercices, periodes, resultats, evaluations,
            evaluationsObjectifs, mock(InstantanePerformanceRepository.class), reglages, situation, mock(MoteurDAlertes.class), verrou);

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

    @Test
    @DisplayName("Un calcul à la fois par processus : le verrou est pris avant d'effacer quoi que ce soit")
    void le_verrou_du_processus_est_pris_d_abord() {
        UUID direction = UUID.randomUUID();
        UUID processus = UUID.randomUUID();
        Exercice exercice = Exercice.builder().annee(2026).statut(StatutExercice.OUVERT)
                .dateDebut(LocalDate.of(2026, 1, 1)).dateFin(LocalDate.of(2026, 12, 31)).build();
        exercice.setId(UUID.randomUUID());
        Objectif objectif = Objectif.builder().structureId(processus).exerciceId(exercice.getId()).actif(true).build();
        objectif.setId(UUID.randomUUID());
        Indicateur indicateur = Indicateur.builder().objectifId(objectif.getId()).structureId(processus)
                .sens(SensPerformance.MAXIMISER).cible(new BigDecimal("98")).seuilCritique(new BigDecimal("95")).build();
        indicateur.setId(UUID.randomUUID());
        indicateur.setDirectionId(direction);
        when(indicateurs.findById(indicateur.getId())).thenReturn(Optional.of(indicateur));
        when(objectifs.findById(objectif.getId())).thenReturn(Optional.of(objectif));
        when(exercices.findById(exercice.getId())).thenReturn(Optional.of(exercice));
        when(situation.charger(processus, exercice, direction)).thenReturn(new SituationDuProcessus.Donnees(processus, exercice,
                List.of(objectif), List.of(indicateur), Map.of(), Map.of(), Set.of(), CalculDeLaPerformance.NIVEAUX_PAR_DEFAUT, 50));

        moteur.recalculerIndicateur(indicateur.getId());

        InOrder ordre = inOrder(verrou, evaluations, evaluationsObjectifs);
        ordre.verify(verrou).prendre(processus);
        ordre.verify(evaluations).supprimerDeLIndicateur(indicateur.getId());
        ordre.verify(verrou).prendre(processus);
        ordre.verify(evaluationsObjectifs).supprimerDesObjectifs(any());
    }

    @Test
    @DisplayName("Recalcul de la direction : tous les verrous d'abord, dans l'ordre de leur clé, avant tout calcul")
    void la_direction_prend_ses_verrous_dans_l_ordre() {
        UUID direction = UUID.randomUUID();
        Exercice exercice = Exercice.builder().annee(2026).statut(StatutExercice.OUVERT)
                .dateDebut(LocalDate.of(2026, 1, 1)).dateFin(LocalDate.of(2026, 12, 31)).build();
        exercice.setId(UUID.randomUUID());
        UUID a = new UUID(0L, 2L);
        UUID b = new UUID(0L, 1L);
        Objectif surA = Objectif.builder().structureId(a).exerciceId(exercice.getId()).actif(true).build();
        surA.setId(UUID.randomUUID());
        Objectif surB = Objectif.builder().structureId(b).exerciceId(exercice.getId()).actif(true).build();
        surB.setId(UUID.randomUUID());
        when(objectifs.findAllByDirectionIdAndActifTrue(direction)).thenReturn(List.of(surA, surB));
        when(exercices.findById(exercice.getId())).thenReturn(Optional.of(exercice));
        when(reglages.findByDirectionId(direction)).thenReturn(Optional.empty());
        when(situation.charger(any(), any(), any())).thenAnswer(i -> new SituationDuProcessus.Donnees(i.getArgument(0),
                exercice, List.of(), List.of(), Map.of(), Map.of(), Set.of(), CalculDeLaPerformance.NIVEAUX_PAR_DEFAUT, 50));

        moteur.recalculerDirection(direction);

        // Les deux premiers verrous, dans l'ordre des clés, avant le premier chargement ; les suivants sont repris.
        ArgumentCaptor<UUID> pris = ArgumentCaptor.forClass(UUID.class);
        verify(verrou, atLeastOnce()).prendre(pris.capture());
        assertThat(pris.getAllValues().subList(0, 2)).containsExactly(b, a);
        InOrder ordre = inOrder(verrou, situation);
        ordre.verify(verrou).prendre(b);
        ordre.verify(situation).charger(eq(a), any(), any());
    }

    @Test
    @DisplayName("La clé du verrou replie les 128 bits de l'identifiant du processus")
    void cle_du_verrou() {
        UUID processus = UUID.randomUUID();
        assertThat(VerrouDuProcessus.cle(processus))
                .isEqualTo(processus.getMostSignificantBits() ^ processus.getLeastSignificantBits())
                .isEqualTo(VerrouDuProcessus.cle(UUID.fromString(processus.toString())));
    }
}
