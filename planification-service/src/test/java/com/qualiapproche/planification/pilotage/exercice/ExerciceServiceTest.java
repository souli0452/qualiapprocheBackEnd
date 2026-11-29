package com.qualiapproche.planification.pilotage.exercice;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.pilotage.Connexion;
import com.qualiapproche.planification.pilotage.resultat.ResultatMesureRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les exercices (UC-21) : un par année, des dates cohérentes, figés une fois clôturés. */
class ExerciceServiceTest {

    private static final UUID MA_DIRECTION = UUID.randomUUID();

    private final ExerciceRepository depot = mock(ExerciceRepository.class);
    private final ResultatMesureRepository resultats = mock(ResultatMesureRepository.class);
    private final ExerciceService service = new ExerciceService(depot, resultats);

    @BeforeEach
    void connecter() {
        Connexion.en(MA_DIRECTION, null);
        when(depot.save(any(Exercice.class))).thenAnswer(i -> i.getArgument(0));
        when(depot.findByDirectionIdAndAnnee(any(), anyInt())).thenReturn(Optional.empty());
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    private static Exercice exercice(UUID direction, StatutExercice statut) {
        Exercice exercice = Exercice.builder().annee(2026).libelle("Exercice 2026")
                .dateDebut(LocalDate.of(2026, 1, 1)).dateFin(LocalDate.of(2026, 12, 31)).statut(statut).build();
        exercice.setId(UUID.randomUUID());
        exercice.setDirectionId(direction);
        return exercice;
    }

    @Test
    @DisplayName("Sans dates ni libellé, l'exercice couvre l'année civile et porte son nom")
    void un_exercice_sans_dates_couvre_l_annee_civile() {
        ExerciceDto cree = service.creer(new ExerciceDto(null, 2027, null, null, null, null));

        assertThat(cree.dateDebut()).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThat(cree.dateFin()).isEqualTo(LocalDate.of(2027, 12, 31));
        assertThat(cree.libelle()).isEqualTo("Exercice 2027");
        assertThat(cree.statut()).isEqualTo(StatutExercice.OUVERT);
    }

    @Test
    @DisplayName("Une fin avant le début, ou une année hors bornes, est refusée")
    void des_dates_incoherentes_sont_refusees() {
        assertThatThrownBy(() -> service.creer(new ExerciceDto(null, 2027, null,
                LocalDate.of(2027, 6, 1), LocalDate.of(2027, 1, 1), null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("date de fin");
        assertThatThrownBy(() -> service.creer(new ExerciceDto(null, 1999, null, null, null, null)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Une même année ne s'ouvre pas deux fois dans la direction")
    void une_annee_ne_s_ouvre_qu_une_fois() {
        when(depot.findByDirectionIdAndAnnee(MA_DIRECTION, 2026))
                .thenReturn(Optional.of(exercice(MA_DIRECTION, StatutExercice.OUVERT)));

        assertThatThrownBy(() -> service.creer(new ExerciceDto(null, 2026, null, null, null, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    @DisplayName("Clôturé, un exercice ne se modifie plus et ne se clôture pas deux fois")
    void un_exercice_cloture_est_fige() {
        Exercice cloture = exercice(MA_DIRECTION, StatutExercice.CLOTURE);
        when(depot.findById(cloture.getId())).thenReturn(Optional.of(cloture));

        assertThatThrownBy(() -> service.cloturer(cloture.getId(), false)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.modifier(cloture.getId(), new ExerciceDto(null, 2026, "Autre", null, null, null)))
                .isInstanceOf(BusinessException.class);
        verify(depot, never()).save(any());
    }

    @Test
    @DisplayName("Clôturer un exercice ouvert le fige")
    void cloturer_fige_l_exercice() {
        Exercice ouvert = exercice(MA_DIRECTION, StatutExercice.OUVERT);
        when(depot.findById(ouvert.getId())).thenReturn(Optional.of(ouvert));

        assertThat(service.cloturer(ouvert.getId(), false).statut()).isEqualTo(StatutExercice.CLOTURE);
    }

    @Test
    @DisplayName("Des résultats en suspens retiennent la clôture, jusqu'à confirmation")
    void des_resultats_en_suspens_retiennent_la_cloture() {
        Exercice ouvert = exercice(MA_DIRECTION, StatutExercice.OUVERT);
        when(depot.findById(ouvert.getId())).thenReturn(Optional.of(ouvert));
        when(resultats.compterDansLExercice(any(), any())).thenReturn(3L);

        assertThatThrownBy(() -> service.cloturer(ouvert.getId(), false))
                .isInstanceOf(BusinessException.class).hasMessageContaining("3 résultat(s)");
        assertThat(service.cloturer(ouvert.getId(), true).statut()).isEqualTo(StatutExercice.CLOTURE);
    }

    @Test
    @DisplayName("L'exercice d'une autre direction est introuvable")
    void l_exercice_d_une_autre_direction_est_introuvable() {
        Exercice ailleurs = exercice(UUID.randomUUID(), StatutExercice.OUVERT);
        when(depot.findById(ailleurs.getId())).thenReturn(Optional.of(ailleurs));

        assertThatThrownBy(() -> service.cloturer(ailleurs.getId(), false))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }
}
