package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.Connexion;
import com.qualiapproche.planification.dto.ExerciceDto;
import com.qualiapproche.planification.entities.Exercice;
import com.qualiapproche.planification.entities.Indicateur;
import com.qualiapproche.planification.entities.Objectif;
import com.qualiapproche.planification.enumeration.StatutExercice;
import com.qualiapproche.planification.enumeration.StatutResultat;
import com.qualiapproche.planification.repository.ExerciceRepository;
import com.qualiapproche.planification.repository.IndicateurRepository;
import com.qualiapproche.planification.repository.ObjectifRepository;
import com.qualiapproche.planification.repository.ResultatMesureRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les exercices (UC-21) : un par année, des dates cohérentes, figés une fois clôturés. */
class ExerciceServiceTest {

    private static final UUID MA_DIRECTION = UUID.randomUUID();

    private final ExerciceRepository depot = mock(ExerciceRepository.class);
    private final ResultatMesureRepository resultats = mock(ResultatMesureRepository.class);
    private final ObjectifRepository objectifs = mock(ObjectifRepository.class);
    private final IndicateurRepository indicateurs = mock(IndicateurRepository.class);
    private final PeriodesDeMesure periodes = mock(PeriodesDeMesure.class);
    private final MoteurDeCalcul moteur = mock(MoteurDeCalcul.class);
    private final ExerciceService service = new ExerciceService(depot, resultats, objectifs, indicateurs, periodes, moteur);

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

    @Test
    @DisplayName("Changer les dates d'un exercice sans résultat redécoupe les périodes de ses indicateurs et recalcule ses processus")
    void changer_les_dates_redecoupe_les_periodes() {
        Exercice ouvert = exercice(MA_DIRECTION, StatutExercice.OUVERT);
        when(depot.findById(ouvert.getId())).thenReturn(Optional.of(ouvert));
        UUID processus = UUID.randomUUID();
        Objectif objectif = Objectif.builder().structureId(processus).exerciceId(ouvert.getId()).build();
        objectif.setId(UUID.randomUUID());
        Indicateur suivi = Indicateur.builder().objectifId(objectif.getId()).actif(true).build();
        Indicateur arrete = Indicateur.builder().objectifId(objectif.getId()).actif(false)
                .dateDesactivation(LocalDate.of(2026, 9, 30)).build();
        suivi.setId(UUID.randomUUID());
        arrete.setId(UUID.randomUUID());
        when(objectifs.findAllByExerciceIdOrderByCodeAsc(ouvert.getId())).thenReturn(List.of(objectif));
        when(indicateurs.findAllByObjectifIdInOrderByCodeAsc(List.of(objectif.getId()))).thenReturn(List.of(suivi, arrete));

        ExerciceDto modifie = service.modifier(ouvert.getId(), new ExerciceDto(null, 2026, null,
                LocalDate.of(2026, 1, 1), LocalDate.of(2027, 3, 31), null));

        assertThat(modifie.dateFin()).isEqualTo(LocalDate.of(2027, 3, 31));
        verify(periodes).regenerer(suivi, ouvert);
        verify(periodes).regenerer(arrete, ouvert);
        verify(periodes).arreter(arrete, LocalDate.of(2026, 9, 30));
        verify(periodes, never()).arreter(eq(suivi), any());
        verify(moteur).recalculerProcessus(processus, ouvert.getId(), MA_DIRECTION);
    }

    @Test
    @DisplayName("Un résultat saisi, même en brouillon, fige les dates de l'exercice : 409, rien n'est redécoupé")
    void un_resultat_saisi_fige_les_dates() {
        Exercice ouvert = exercice(MA_DIRECTION, StatutExercice.OUVERT);
        when(depot.findById(ouvert.getId())).thenReturn(Optional.of(ouvert));
        when(resultats.compterDansLExercice(eq(ouvert.getId()), eq(EnumSet.allOf(StatutResultat.class)))).thenReturn(1L);

        assertThatThrownBy(() -> service.modifier(ouvert.getId(), new ExerciceDto(null, 2026, null,
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 12, 31), null)))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.getMessage()).contains("résultats sont déjà saisis");
                });
        verify(depot, never()).save(any());
        verify(periodes, never()).regenerer(any(), any());
        verify(moteur, never()).recalculerProcessus(any(), any(), any());
    }

    @Test
    @DisplayName("Changer le seul libellé ne touche ni aux périodes ni aux calculs, résultats saisis ou non")
    void changer_le_libelle_seulement() {
        Exercice ouvert = exercice(MA_DIRECTION, StatutExercice.OUVERT);
        when(depot.findById(ouvert.getId())).thenReturn(Optional.of(ouvert));
        when(resultats.compterDansLExercice(any(), any())).thenReturn(5L);

        assertThat(service.modifier(ouvert.getId(), new ExerciceDto(null, 2026, "Exercice budgétaire 2026", null, null, null))
                .libelle()).isEqualTo("Exercice budgétaire 2026");
        verify(periodes, never()).regenerer(any(), any());
        verify(moteur, never()).recalculerProcessus(any(), any(), any());
    }
}
