package com.qualiapproche.contexte.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.contexte.Connexion;
import com.qualiapproche.contexte.dto.EvalPertinenceSaisie;
import com.qualiapproche.contexte.dto.NoteSaisie;
import com.qualiapproche.contexte.dto.PIModificationSaisie;
import com.qualiapproche.contexte.entities.CriterePertinence;
import com.qualiapproche.contexte.entities.PartieInteressee;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.NiveauPriorite;
import com.qualiapproche.contexte.enumeration.Pertinence;
import com.qualiapproche.contexte.enumeration.StatutPI;
import com.qualiapproche.contexte.enumeration.StrategieRelation;
import com.qualiapproche.contexte.numerotation.Numerotation;
import com.qualiapproche.contexte.repository.CriterePertinenceRepository;
import com.qualiapproche.contexte.repository.EvaluationPertinenceRepository;
import com.qualiapproche.contexte.repository.NoteCritereRepository;
import com.qualiapproche.contexte.repository.PartieInteresseeRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Le registre des parties intéressées : soumission, évaluation, responsable, archivage. */
class PartieInteresseeServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();

    private final PartieInteresseeRepository depot = mock(PartieInteresseeRepository.class);
    private final EvaluationPertinenceRepository evaluations = mock(EvaluationPertinenceRepository.class);
    private final CriterePertinenceRepository criteres = mock(CriterePertinenceRepository.class);
    private final CalculPertinence calcul = mock(CalculPertinence.class);
    private final CourrielsDesPartiesInteressees notifications = mock(CourrielsDesPartiesInteressees.class);
    private final ConfigurationPIPService configuration = mock(ConfigurationPIPService.class);
    private final Journal journal = mock(Journal.class);
    private final Organisme organisme = mock(Organisme.class);
    private final WorkflowPIFacade circuit = mock(WorkflowPIFacade.class);
    private final PermissionChecker perm = mock(PermissionChecker.class);
    private final PartieInteresseeService service = new PartieInteresseeService(depot,
            new AccesAuxPartiesInteressees(depot, perm), evaluations,
            mock(NoteCritereRepository.class), criteres, mock(Numerotation.class), calcul, notifications, configuration,
            journal, organisme, circuit, mock(ApplicationEventPublisher.class));

    @BeforeEach
    void connecter() {
        Connexion.en(DIRECTION, null);
        when(depot.save(any())).thenAnswer(i -> i.getArgument(0));
        when(evaluations.save(any())).thenAnswer(i -> i.getArgument(0));
        when(configuration.reglages(DIRECTION)).thenReturn(new ConfigurationPIPService.Reglages(60, 40, 6, 12, 24));
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    @Test
    @DisplayName("Soumettre ouvre le circuit de qualification et l'inscrit au journal")
    void soumettre() {
        PartieInteressee pi = fiche(StatutPI.BROUILLON);

        service.soumettre(pi.getId());

        assertThat(pi.getStatut()).isEqualTo(StatutPI.EN_ANALYSE);
        verify(circuit).demarrerCircuitQualification(pi.getId(), "PI-2026-001");
        verify(journal).action(any(), eq(ActionJournal.DECISION), eq("statut"), eq(StatutPI.BROUILLON), eq(StatutPI.EN_ANALYSE));
    }

    @Test
    @DisplayName("Le moteur injoignable fait échouer la soumission, sans rien annoncer")
    void soumettreSansMoteur() {
        PartieInteressee pi = fiche(StatutPI.BROUILLON);
        doThrow(new BusinessException("Le moteur ne répond pas", HttpStatus.SERVICE_UNAVAILABLE))
                .when(circuit).demarrerCircuitQualification(any(), any());

        assertThatThrownBy(() -> service.soumettre(pi.getId())).isInstanceOf(BusinessException.class);
        verify(notifications, never()).annoncerLeStatut(any(), any());
    }

    @Test
    @DisplayName("Le score de l'historique s'arrondit comme celui de la fiche : 59,9 vaut 60 des deux côtés")
    void arrondi() {
        PartieInteressee pi = fiche(StatutPI.EN_ANALYSE);
        when(perm.detient("PI_MANAGE")).thenReturn(true);
        CriterePertinence critere = critere(100);
        when(calcul.calculer(any(), any())).thenReturn(new CalculPertinence.ResultatCalcul(new BigDecimal("59.90"), false));

        assertThat(service.evaluerPertinence(pi.getId(), notes(4, 3, critere)).score()).isEqualTo(60);

        assertThat(pi.getPertinence()).isEqualTo(Pertinence.PERTINENTE);
        assertThat(pi.getStrategieRelation()).isEqualTo(StrategieRelation.PARTENARIAT_APPROFONDI);
        assertThat(pi.getPriorite()).isEqualTo(NiveauPriorite.HAUTE);
    }

    @Test
    @DisplayName("Des poids qui ne totalisent pas 100 bloquent l'évaluation : le score serait faux")
    void poidsIncomplets() {
        PartieInteressee pi = fiche(StatutPI.EN_ANALYSE);
        when(perm.detient("PI_MANAGE")).thenReturn(true);
        CriterePertinence critere = critere(80);

        assertThatThrownBy(() -> service.evaluerPertinence(pi.getId(), notes(1, 1, critere)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("80");
        verify(evaluations, never()).save(any());
    }

    @Test
    @DisplayName("Une réévaluation actualise la stratégie proposée, jamais celle qu'on a choisie")
    void strategieChoisie() {
        PartieInteressee pi = new PartieInteressee();
        pi.situer(1, 1);
        assertThat(pi.getStrategieRelation()).isEqualTo(StrategieRelation.SURVEILLANCE_PASSIVE);
        pi.situer(1, 4);
        assertThat(pi.getStrategieRelation()).isEqualTo(StrategieRelation.INFORMATION_REGULIERE);

        pi.setStrategieRelation(StrategieRelation.GESTION_CONFLITS);
        pi.situer(4, 4);

        assertThat(pi.getStrategieRelation()).isEqualTo(StrategieRelation.GESTION_CONFLITS);
        assertThat(pi.getPriorite()).isEqualTo(NiveauPriorite.CRITIQUE);
    }

    @Test
    @DisplayName("Le responsable désigné est vérifié auprès de l'annuaire, et le changement journalisé")
    void responsable() {
        PartieInteressee pi = fiche(StatutPI.BROUILLON);
        UUID designe = UUID.randomUUID();
        when(organisme.personneRetenue(designe, null)).thenReturn(designe);

        service.modifier(pi.getId(), new PIModificationSaisie("Mairie", null, null, null, null, null, null, false, null,
                designe, null, null, null));

        assertThat(pi.getResponsableId()).isEqualTo(designe);
        verify(journal).modifications(any(), any(), any());
    }

    @Test
    @DisplayName("Archiver demande un motif, ne se fait qu'une fois, et le motif reste sur la fiche")
    void archiver() {
        PartieInteressee pi = fiche(StatutPI.PERTINENTE);

        assertThatThrownBy(() -> service.archiver(pi.getId(), " ")).hasMessageContaining("motif");
        assertThat(pi.isArchive()).isFalse();
        service.archiver(pi.getId(), "Fin du contrat");
        assertThat(pi.getMotifArchivage()).isEqualTo("Fin du contrat");
        assertThatThrownBy(() -> service.archiver(pi.getId(), "Encore")).hasMessageContaining("déjà archivée");
    }

    @ParameterizedTest
    @EnumSource(value = StatutPI.class, names = {"EN_ANALYSE", "A_VALIDER"})
    @DisplayName("Une fiche dont le circuit court ne s'archive pas")
    void archiverEnCircuit(StatutPI statut) {
        PartieInteressee pi = fiche(statut);

        assertThatThrownBy(() -> service.archiver(pi.getId(), "Motif")).hasMessageContaining("circuit");
    }

    private PartieInteressee fiche(StatutPI statut) {
        PartieInteressee pi = new PartieInteressee();
        pi.setId(UUID.randomUUID());
        pi.setDirectionId(DIRECTION);
        pi.setCreatedById("utilisateur");
        pi.setReference("PI-2026-001");
        pi.setDenomination("Mairie");
        pi.setStatut(statut);
        when(depot.findById(pi.getId())).thenReturn(Optional.of(pi));
        return pi;
    }

    private CriterePertinence critere(int poids) {
        CriterePertinence critere = new CriterePertinence();
        critere.setId(UUID.randomUUID());
        critere.setCode("C1");
        critere.setPoids(poids);
        critere.setActif(true);
        when(criteres.findByDirectionIdAndActifTrueOrderByOrdre(DIRECTION)).thenReturn(List.of(critere));
        return critere;
    }

    private static EvalPertinenceSaisie notes(int pouvoir, int interet, CriterePertinence critere) {
        return new EvalPertinenceSaisie(LocalDate.now(), pouvoir, interet, List.of(new NoteSaisie(critere.getId(), 3, null)), null);
    }
}
