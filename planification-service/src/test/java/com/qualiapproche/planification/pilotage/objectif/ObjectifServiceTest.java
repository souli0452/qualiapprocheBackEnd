package com.qualiapproche.planification.pilotage.objectif;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.pilotage.Connexion;
import com.qualiapproche.planification.pilotage.calcul.MoteurDeCalcul;
import com.qualiapproche.planification.pilotage.exercice.Exercice;
import com.qualiapproche.planification.pilotage.exercice.ExerciceRepository;
import com.qualiapproche.planification.pilotage.exercice.ExerciceService;
import com.qualiapproche.planification.pilotage.exercice.StatutExercice;
import com.qualiapproche.planification.pilotage.indicateur.IndicateurRepository;
import com.qualiapproche.planification.pilotage.journal.Journal;
import com.qualiapproche.planification.pilotage.numerotation.NumerotationDuPilotage;
import com.qualiapproche.planification.pilotage.parametrage.TypeObjectif;
import com.qualiapproche.planification.pilotage.parametrage.TypeObjectifRepository;
import com.qualiapproche.planification.pilotage.processus.ProcessusService;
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
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les objectifs (UC-09) : réservés au pilote, sur un exercice ouvert, codés et journalisés. */
class ObjectifServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID PROCESSUS = UUID.randomUUID();

    private final ObjectifRepository depot = mock(ObjectifRepository.class);
    private final IndicateurRepository indicateurs = mock(IndicateurRepository.class);
    private final TypeObjectifRepository types = mock(TypeObjectifRepository.class);
    private final ExerciceRepository exercicesLus = mock(ExerciceRepository.class);
    private final ExerciceService exercices = mock(ExerciceService.class);
    private final ProcessusService processus = mock(ProcessusService.class);
    private final NumerotationDuPilotage numerotation = mock(NumerotationDuPilotage.class);
    private final Journal journal = mock(Journal.class);
    private final MoteurDeCalcul moteur = mock(MoteurDeCalcul.class);
    private final ObjectifService service = new ObjectifService(depot, indicateurs, types, exercicesLus, exercices,
            processus, numerotation, journal, moteur);

    private Exercice exercice;
    private TypeObjectif type;

    @BeforeEach
    void preparer() {
        Connexion.en(DIRECTION, PROCESSUS);
        exercice = Exercice.builder().annee(2026).libelle("Exercice 2026").statut(StatutExercice.OUVERT)
                .dateDebut(LocalDate.of(2026, 1, 1)).dateFin(LocalDate.of(2026, 12, 31)).build();
        exercice.setId(UUID.randomUUID());
        type = TypeObjectif.builder().code("OPERATIONNEL").libelle("Opérationnel").actif(true).build();
        type.setId(UUID.randomUUID());
        type.setDirectionId(DIRECTION);
        when(exercices.ouvert(exercice.getId())).thenReturn(exercice);
        when(types.findById(type.getId())).thenReturn(Optional.of(type));
        when(depot.save(any(Objectif.class))).thenAnswer(i -> {
            Objectif o = i.getArgument(0);
            if (o.getId() == null) {
                o.setId(UUID.randomUUID());
                o.setDirectionId(DIRECTION);
            }
            return o;
        });
        when(processus.sigle(PROCESSUS)).thenReturn("GSI");
        when(numerotation.objectif(PROCESSUS, "GSI", DIRECTION)).thenReturn("OBJ-GSI-01");
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    private ObjectifSaisie saisie(String intitule, UUID parent) {
        return new ObjectifSaisie(intitule, null, type.getId(), exercice.getId(), parent, "resp-1", null, null);
    }

    private Objectif existant(UUID parent) {
        Objectif o = Objectif.builder().code("OBJ-GSI-0" + (parent == null ? 1 : 2)).intitule("Objectif existant")
                .structureId(PROCESSUS).exerciceId(exercice.getId()).typeObjectifId(type.getId())
                .objectifParentId(parent).responsableId("resp-1").actif(true)
                .dateDebut(exercice.getDateDebut()).dateFin(exercice.getDateFin()).build();
        o.setId(UUID.randomUUID());
        o.setDirectionId(DIRECTION);
        when(depot.findById(o.getId())).thenReturn(Optional.of(o));
        return o;
    }

    @Test
    @DisplayName("Un objectif créé reçoit son code, les dates de l'exercice et une ligne de journal")
    void creer_un_objectif() {
        ObjectifDto cree = service.creer(PROCESSUS, saisie("  Réduire les incidents  ", null));

        assertThat(cree.code()).isEqualTo("OBJ-GSI-01");
        assertThat(cree.intitule()).isEqualTo("Réduire les incidents");
        assertThat(cree.dateDebut()).isEqualTo(exercice.getDateDebut());
        assertThat(cree.dateFin()).isEqualTo(exercice.getDateFin());
        verify(processus).exigerPilote(PROCESSUS);
        verify(journal).creation(any());
    }

    @Test
    @DisplayName("Un intitulé de moins de 5 caractères est refusé")
    void intitule_trop_court() {
        assertThatThrownBy(() -> service.creer(PROCESSUS, saisie("Abc", null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("5 caractères");
        verify(depot, never()).save(any());
    }

    @Test
    @DisplayName("Qui n'est pas pilote du processus ne crée pas d'objectif")
    void reserve_au_pilote() {
        doThrow(new BusinessException("réservé", HttpStatus.FORBIDDEN)).when(processus).exigerPilote(PROCESSUS);

        assertThatThrownBy(() -> service.creer(PROCESSUS, saisie("Réduire les incidents", null)))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        verify(numerotation, never()).objectif(any(), any(), any());
    }

    @Test
    @DisplayName("Une échéance avant le début est refusée")
    void echeance_avant_debut() {
        ObjectifSaisie saisie = new ObjectifSaisie("Réduire les incidents", null, type.getId(), exercice.getId(), null,
                "resp-1", LocalDate.of(2026, 6, 1), LocalDate.of(2026, 3, 1));

        assertThatThrownBy(() -> service.creer(PROCESSUS, saisie)).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Un objectif ne se décline pas de l'un de ses propres descendants")
    void pas_de_declinaison_circulaire() {
        Objectif strategique = existant(null);
        Objectif operationnel = existant(strategique.getId());

        assertThatThrownBy(() -> service.modifier(strategique.getId(), saisie("Objectif existant", operationnel.getId())))
                .isInstanceOf(BusinessException.class).hasMessageContaining("rond");
    }

    @Test
    @DisplayName("Modifier journalise les champs changés")
    void modifier_journalise() {
        Objectif objectif = existant(null);

        service.modifier(objectif.getId(), saisie("Réduire de moitié les incidents", null));

        verify(exercices, atLeastOnce()).ouvert(exercice.getId());
        verify(journal).modifications(any(), anyMap(), anyMap());
        assertThat(objectif.getIntitule()).isEqualTo("Réduire de moitié les incidents");
    }

    @Test
    @DisplayName("Un objectif d'une autre direction est introuvable")
    void autre_direction() {
        Objectif ailleurs = existant(null);
        ailleurs.setDirectionId(UUID.randomUUID());

        assertThatThrownBy(() -> service.lire(ailleurs.getId()))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(processus, never()).exigerAcces(eq(PROCESSUS));
    }
}
