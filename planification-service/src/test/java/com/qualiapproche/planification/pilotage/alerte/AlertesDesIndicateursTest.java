package com.qualiapproche.planification.pilotage.alerte;

import com.qualiapproche.planification.pilotage.calcul.EvaluationIndicateur;
import com.qualiapproche.planification.pilotage.calcul.EvaluationIndicateurRepository;
import com.qualiapproche.planification.pilotage.exercice.Exercice;
import com.qualiapproche.planification.pilotage.exercice.ExerciceRepository;
import com.qualiapproche.planification.pilotage.exercice.StatutExercice;
import com.qualiapproche.planification.pilotage.indicateur.Indicateur;
import com.qualiapproche.planification.pilotage.indicateur.IndicateurRepository;
import com.qualiapproche.planification.pilotage.indicateur.PeriodeMesure;
import com.qualiapproche.planification.pilotage.indicateur.PeriodeMesureRepository;
import com.qualiapproche.planification.pilotage.objectif.Objectif;
import com.qualiapproche.planification.pilotage.objectif.ObjectifRepository;
import com.qualiapproche.planification.pilotage.parametrage.CodesPilotage;
import com.qualiapproche.planification.pilotage.parametrage.TypeAlerte;
import com.qualiapproche.planification.pilotage.resultat.ResultatMesure;
import com.qualiapproche.planification.pilotage.resultat.ResultatMesureRepository;
import com.qualiapproche.planification.pilotage.resultat.StatutResultat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Les règles AL-01, AL-02, AL-03 et AL-09 sur les indicateurs d'un processus. */
class AlertesDesIndicateursTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID PROCESSUS = UUID.randomUUID();
    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 11, 20);

    private final ObjectifRepository objectifs = mock(ObjectifRepository.class);
    private final ExerciceRepository exercices = mock(ExerciceRepository.class);
    private final IndicateurRepository indicateurs = mock(IndicateurRepository.class);
    private final EvaluationIndicateurRepository evaluations = mock(EvaluationIndicateurRepository.class);
    private final PeriodeMesureRepository periodes = mock(PeriodeMesureRepository.class);
    private final ResultatMesureRepository resultats = mock(ResultatMesureRepository.class);
    private final AlertesDesIndicateurs source = new AlertesDesIndicateurs(objectifs, exercices, indicateurs, evaluations,
            periodes, resultats);

    private Exercice exercice;
    private Indicateur indicateur;
    private final Map<String, TypeAlerte> regles = new HashMap<>();

    @BeforeEach
    void preparer() {
        exercice = Exercice.builder().statut(StatutExercice.OUVERT).build();
        exercice.setId(UUID.randomUUID());
        Objectif objectif = Objectif.builder().structureId(PROCESSUS).exerciceId(exercice.getId()).actif(true).build();
        objectif.setId(UUID.randomUUID());
        objectif.setDirectionId(DIRECTION);
        indicateur = Indicateur.builder().code("IND-GSI-05").objectifId(objectif.getId()).actif(true).build();
        indicateur.setId(UUID.randomUUID());
        when(objectifs.findAllByStructureIdOrderByCodeAsc(PROCESSUS)).thenReturn(List.of(objectif));
        when(exercices.findById(exercice.getId())).thenReturn(Optional.of(exercice));
        when(indicateurs.findAllByObjectifIdInOrderByCodeAsc(any())).thenReturn(List.of(indicateur));
        for (String[] r : new String[][]{{"AL-01", "2"}, {"AL-02", "3"}, {"AL-03", "0"}, {"AL-09", "0"}}) {
            regles.put(r[0], TypeAlerte.builder().code(r[0]).seuil(Integer.parseInt(r[1])).build());
        }
    }

    private List<Candidat> candidats() {
        return source.candidats(new SourceDAlertes.Contexte(PROCESSUS, DIRECTION, regles, AUJOURDHUI));
    }

    private void derniereEvaluation(String statut, int sousSeuil, int degradations) {
        when(evaluations.findAllByIndicateurIdInOrderByDateDebutAsc(any())).thenReturn(List.of(EvaluationIndicateur.builder()
                .indicateurId(indicateur.getId()).statut(statut).periodesSousSeuil(sousSeuil)
                .degradationsConsecutives(degradations).build()));
    }

    private PeriodeMesure periodeEchueLe(LocalDate echeance) {
        PeriodeMesure p = PeriodeMesure.builder().indicateurId(indicateur.getId()).libelle("Sept. 2026").dateEcheance(echeance).build();
        p.setId(UUID.randomUUID());
        when(periodes.findAllByIndicateurIdInOrderByDateDebutAsc(any())).thenReturn(List.of(p));
        return p;
    }

    @Test
    @DisplayName("AL-01 dès le seuil de périodes au-delà du seuil critique ; AL-02 dès le seuil de dégradations")
    void al01_al02() {
        derniereEvaluation(CodesPilotage.NON_ATTEINT, 2, 3);

        assertThat(candidats()).extracting(Candidat::typeCode).containsExactly("AL-01", "AL-02");
        assertThat(candidats().get(0).message()).contains("IND-GSI-05").contains("2 périodes");

        derniereEvaluation(CodesPilotage.NON_ATTEINT, 1, 2);
        assertThat(candidats()).isEmpty();
    }

    @Test
    @DisplayName("AL-03 sur une mesure non validée après l'échéance ; Élevé au-delà de 15 jours ; rien une fois validée")
    void al03() {
        when(evaluations.findAllByIndicateurIdInOrderByDateDebutAsc(any())).thenReturn(List.of());
        PeriodeMesure p = periodeEchueLe(AUJOURDHUI.minusDays(20));

        assertThat(candidats()).singleElement().satisfies(c -> {
            assertThat(c.typeCode()).isEqualTo("AL-03");
            assertThat(c.objetId()).isEqualTo(p.getId());
            assertThat(c.niveauCode()).isEqualTo(CodesPilotage.ELEVE);
        });

        periodeEchueLe(AUJOURDHUI.minusDays(3));
        assertThat(candidats()).singleElement().satisfies(c -> assertThat(c.niveauCode()).isNull());

        PeriodeMesure validee = periodeEchueLe(AUJOURDHUI.minusDays(3));
        when(resultats.findAllByIndicateurIdInAndStatutIn(any(), eq(StatutResultat.COMPTES)))
                .thenReturn(List.of(ResultatMesure.builder().periodeMesureId(validee.getId()).build()));
        assertThat(candidats()).isEmpty();
    }

    @Test
    @DisplayName("AL-09 sur un résultat soumis qui attend le pilote")
    void al09() {
        ResultatMesure soumis = ResultatMesure.builder().indicateurId(indicateur.getId())
                .dateSoumission(LocalDateTime.of(2026, 11, 17, 10, 0)).build();
        soumis.setId(UUID.randomUUID());
        when(resultats.findAllByIndicateurIdInAndStatutIn(any(), eq(StatutResultat.EN_ATTENTE))).thenReturn(List.of(soumis));

        assertThat(candidats()).singleElement().satisfies(c -> {
            assertThat(c.typeCode()).isEqualTo("AL-09");
            assertThat(c.objetType()).isEqualTo(ObjetCible.RESULTAT_MESURE);
            assertThat(c.message()).contains("depuis 3 jours");
        });
    }

    @Test
    @DisplayName("Une règle retirée ne relève rien ; un exercice clôturé non plus")
    void regle_retiree_ou_exercice_cloture() {
        derniereEvaluation(CodesPilotage.NON_ATTEINT, 5, 0);
        regles.remove("AL-01");
        assertThat(candidats()).isEmpty();

        regles.put("AL-01", TypeAlerte.builder().code("AL-01").seuil(2).build());
        exercice.setStatut(StatutExercice.CLOTURE);
        assertThat(candidats()).isEmpty();
    }
}
