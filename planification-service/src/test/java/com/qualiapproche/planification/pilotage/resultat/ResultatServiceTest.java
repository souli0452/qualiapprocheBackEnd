package com.qualiapproche.planification.pilotage.resultat;

import com.qualiapproche.common.dto.WorkflowSummaryDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.pilotage.Connexion;
import com.qualiapproche.planification.pilotage.calcul.MoteurDeCalcul;
import com.qualiapproche.planification.pilotage.exercice.Exercice;
import com.qualiapproche.planification.pilotage.exercice.ExerciceRepository;
import com.qualiapproche.planification.pilotage.exercice.ExerciceService;
import com.qualiapproche.planification.pilotage.exercice.StatutExercice;
import com.qualiapproche.planification.pilotage.indicateur.FrequenceMesure;
import com.qualiapproche.planification.pilotage.indicateur.Indicateur;
import com.qualiapproche.planification.pilotage.indicateur.IndicateurRepository;
import com.qualiapproche.planification.pilotage.indicateur.IndicateurService;
import com.qualiapproche.planification.pilotage.indicateur.OrigineDonnee;
import com.qualiapproche.planification.pilotage.indicateur.PeriodeMesure;
import com.qualiapproche.planification.pilotage.indicateur.PeriodeMesureRepository;
import com.qualiapproche.planification.pilotage.indicateur.SensPerformance;
import com.qualiapproche.planification.pilotage.journal.ActionJournal;
import com.qualiapproche.planification.pilotage.journal.Journal;
import com.qualiapproche.planification.pilotage.journal.JournalPilotageRepository;
import com.qualiapproche.planification.pilotage.objectif.Objectif;
import com.qualiapproche.planification.pilotage.objectif.ObjectifRepository;
import com.qualiapproche.planification.pilotage.parametrage.CodesPilotage;
import com.qualiapproche.planification.pilotage.parametrage.UniteMesure;
import com.qualiapproche.planification.pilotage.parametrage.UniteMesureRepository;
import com.qualiapproche.planification.pilotage.processus.ProcessusService;
import feign.FeignException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Les résultats (UC-12 à UC-15) : qui saisit, quand, dans quelles bornes ; la soumission au circuit
 * de workflow-service ; la décision du pilote, prise ici ou reçue du circuit.
 */
class ResultatServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID PROCESSUS = UUID.randomUUID();

    private final ResultatMesureRepository depot = mock(ResultatMesureRepository.class);
    private final PeriodeMesureRepository periodes = mock(PeriodeMesureRepository.class);
    private final IndicateurRepository indicateursLus = mock(IndicateurRepository.class);
    private final IndicateurService indicateurs = mock(IndicateurService.class);
    private final ObjectifRepository objectifs = mock(ObjectifRepository.class);
    private final ExerciceRepository exercicesLus = mock(ExerciceRepository.class);
    private final ExerciceService exercices = mock(ExerciceService.class);
    private final UniteMesureRepository unites = mock(UniteMesureRepository.class);
    private final PieceJustificativeRepository piecesLues = mock(PieceJustificativeRepository.class);
    private final PiecesJustificatives pieces = mock(PiecesJustificatives.class);
    private final CircuitClient circuit = mock(CircuitClient.class);
    private final ProcessusService processus = mock(ProcessusService.class);
    private final Journal journal = mock(Journal.class);
    private final JournalPilotageRepository historique = mock(JournalPilotageRepository.class);
    private final MoteurDeCalcul moteur = mock(MoteurDeCalcul.class);
    private final ResultatService service = new ResultatService(depot, periodes, indicateursLus, indicateurs, objectifs,
            exercicesLus, exercices, unites, piecesLues, pieces, circuit, processus, journal, historique, moteur);

    private Indicateur indicateur;
    private PeriodeMesure periodeEchue;

    @BeforeEach
    void preparer() {
        Connexion.en(DIRECTION, PROCESSUS);
        Exercice exercice = Exercice.builder().annee(2026).statut(StatutExercice.OUVERT)
                .dateDebut(LocalDate.of(2026, 1, 1)).dateFin(LocalDate.of(2026, 12, 31)).build();
        exercice.setId(UUID.randomUUID());
        Objectif objectif = Objectif.builder().code("OBJ-GSI-01").structureId(PROCESSUS).exerciceId(exercice.getId()).build();
        objectif.setId(UUID.randomUUID());
        UniteMesure pourcent = UniteMesure.builder().libelle("Pourcentage").symbole("%")
                .valeurMin(BigDecimal.ZERO).valeurMax(new BigDecimal("100")).build();
        pourcent.setId(UUID.randomUUID());

        indicateur = Indicateur.builder().code("IND-GSI-01").intitule("Disponibilité").objectifId(objectif.getId())
                .structureId(PROCESSUS).uniteMesureId(pourcent.getId()).sens(SensPerformance.MAXIMISER)
                .frequence(FrequenceMesure.MENSUELLE).poids(2).origine(OrigineDonnee.MANUELLE)
                .cible(new BigDecimal("98")).seuilCritique(new BigDecimal("95")).responsableMesureId("resp-mesure")
                .actif(true).dateActivation(exercice.getDateDebut()).build();
        indicateur.setId(UUID.randomUUID());
        indicateur.setDirectionId(DIRECTION);

        periodeEchue = periode(LocalDate.now().minusMonths(1).withDayOfMonth(1), "Mois passé");

        when(indicateurs.deLaDirection(indicateur.getId())).thenReturn(indicateur);
        when(indicateursLus.findById(indicateur.getId())).thenReturn(Optional.of(indicateur));
        when(objectifs.findById(objectif.getId())).thenReturn(Optional.of(objectif));
        when(exercicesLus.findById(exercice.getId())).thenReturn(Optional.of(exercice));
        when(exercices.ouvert(exercice.getId())).thenReturn(exercice);
        when(unites.findById(pourcent.getId())).thenReturn(Optional.of(pourcent));
        when(processus.estPiloteOuCopilote(PROCESSUS)).thenReturn(true);
        when(depot.findByPeriodeMesureId(any())).thenReturn(Optional.empty());
        when(depot.save(any(ResultatMesure.class))).thenAnswer(i -> {
            ResultatMesure r = i.getArgument(0);
            if (r.getId() == null) {
                r.setId(UUID.randomUUID());
                r.setDirectionId(DIRECTION);
            }
            return r;
        });
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    private PeriodeMesure periode(LocalDate debut, String libelle) {
        PeriodeMesure p = PeriodeMesure.builder().indicateurId(indicateur.getId()).libelle(libelle)
                .dateDebut(debut).dateFin(debut.plusMonths(1).minusDays(1)).dateEcheance(debut.plusMonths(1).plusDays(4)).build();
        p.setId(UUID.randomUUID());
        p.setDirectionId(DIRECTION);
        when(periodes.findById(p.getId())).thenReturn(Optional.of(p));
        return p;
    }

    private ResultatMesure resultat(StatutResultat statut, String valeur) {
        ResultatMesure r = ResultatMesure.builder().periodeMesureId(periodeEchue.getId()).indicateurId(indicateur.getId())
                .structureId(PROCESSUS).valeur(new BigDecimal(valeur)).statut(statut).saisiParId("utilisateur").build();
        r.setId(UUID.randomUUID());
        r.setDirectionId(DIRECTION);
        when(depot.findById(r.getId())).thenReturn(Optional.of(r));
        when(depot.findByPeriodeMesureId(periodeEchue.getId())).thenReturn(Optional.of(r));
        return r;
    }

    // ------------------------------------------------------------------ saisie

    @Test
    @DisplayName("Une saisie enregistre un brouillon, avec son aperçu, et se journalise")
    void saisir_un_brouillon() {
        ResultatDto saisi = service.saisir(periodeEchue.getId(), new ResultatSaisie(new BigDecimal("96"), " RAS ", null));

        assertThat(saisi.statut()).isEqualTo(StatutResultat.BROUILLON);
        assertThat(saisi.commentaire()).isEqualTo("RAS");
        assertThat(saisi.apercu().statut()).isEqualTo(CodesPilotage.VIGILANCE);
        assertThat(saisi.apercu().ecart()).isEqualByComparingTo("-2");
        verify(journal).creation(any());
    }

    @Test
    @DisplayName("Une période non échue ne se saisit pas")
    void periode_non_echue() {
        PeriodeMesure courante = periode(LocalDate.now().withDayOfMonth(1).plusMonths(1), "Mois prochain");

        assertThatThrownBy(() -> service.saisir(courante.getId(), new ResultatSaisie(BigDecimal.ONE, null, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("n'est pas échue");
    }

    @Test
    @DisplayName("Une valeur vide ou hors des bornes de l'unité est refusée")
    void valeur_vide_ou_hors_bornes() {
        assertThatThrownBy(() -> service.saisir(periodeEchue.getId(), new ResultatSaisie(null, null, null)))
                .hasMessageContaining("obligatoire");
        assertThatThrownBy(() -> service.saisir(periodeEchue.getId(), new ResultatSaisie(new BigDecimal("101"), null, null)))
                .hasMessageContaining("bornes");
        verify(depot, never()).save(any());
    }

    @Test
    @DisplayName("Ni pilote, ni copilote, ni responsable de la mesure : la saisie est refusée")
    void saisie_reservee() {
        when(processus.estPiloteOuCopilote(PROCESSUS)).thenReturn(false);

        assertThatThrownBy(() -> service.saisir(periodeEchue.getId(), new ResultatSaisie(BigDecimal.TEN, null, null)))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    @DisplayName("Le responsable de la mesure saisit son indicateur sans être pilote ni copilote")
    void le_responsable_de_la_mesure_saisit() {
        when(processus.estPiloteOuCopilote(PROCESSUS)).thenReturn(false);
        indicateur.setResponsableMesureId("utilisateur");

        assertThat(service.saisir(periodeEchue.getId(), new ResultatSaisie(BigDecimal.TEN, null, null)).statut())
                .isEqualTo(StatutResultat.BROUILLON);
    }

    @Test
    @DisplayName("Corriger un résultat rejeté le remet en brouillon et journalise l'ancienne valeur")
    void corriger_un_rejet() {
        resultat(StatutResultat.REJETE, "90");

        ResultatDto corrige = service.saisir(periodeEchue.getId(), new ResultatSaisie(new BigDecimal("97"), null, null));

        assertThat(corrige.statut()).isEqualTo(StatutResultat.BROUILLON);
        verify(journal).action(any(), eq(ActionJournal.MODIFICATION), eq("valeur"), eq("90"), eq("97"));
    }

    @Test
    @DisplayName("Un résultat soumis ou validé ne se ressaisit pas")
    void soumis_ou_valide_fige() {
        resultat(StatutResultat.SOUMIS, "90");

        assertThatThrownBy(() -> service.saisir(periodeEchue.getId(), new ResultatSaisie(BigDecimal.TEN, null, null)))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    // ------------------------------------------------------------------ soumission

    @Test
    @DisplayName("Sans pièce, un indicateur à preuve obligatoire ne se soumet pas")
    void preuve_obligatoire() {
        indicateur.setPreuveObligatoire(true);
        ResultatMesure brouillon = resultat(StatutResultat.BROUILLON, "96");

        assertThatThrownBy(() -> service.soumettre(brouillon.getId())).hasMessageContaining("pièce justificative");
        verify(circuit, never()).ouvrir(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    @DisplayName("Soumettre ouvre le circuit dans la structure du processus, avec une référence lisible")
    void soumettre_ouvre_le_circuit() {
        ResultatMesure brouillon = resultat(StatutResultat.BROUILLON, "96");
        WorkflowSummaryDto resume = new WorkflowSummaryDto();
        resume.setId(UUID.randomUUID());
        when(circuit.circuitAOuvrir("RESULTAT_MESURE")).thenReturn(resume);

        ResultatDto soumis = service.soumettre(brouillon.getId());

        assertThat(soumis.statut()).isEqualTo(StatutResultat.SOUMIS);
        verify(circuit).ouvrir(brouillon.getId(), "RESULTAT_MESURE", resume.getId(), "IND-GSI-01 · Mois passé",
                PROCESSUS.toString());
        verify(journal).action(any(), eq(ActionJournal.SOUMISSION), eq("valeur"), any(), eq("96"));
    }

    @Test
    @DisplayName("Sans circuit configuré, rien n'est soumis et la raison est dite")
    void sans_circuit() {
        ResultatMesure brouillon = resultat(StatutResultat.BROUILLON, "96");
        when(circuit.circuitAOuvrir("RESULTAT_MESURE")).thenThrow(mock(FeignException.NotFound.class));

        assertThatThrownBy(() -> service.soumettre(brouillon.getId())).hasMessageContaining("Aucun circuit");
        assertThat(brouillon.getStatut()).isEqualTo(StatutResultat.BROUILLON);
    }

    // ------------------------------------------------------------------ décision

    @Test
    @DisplayName("Le pilote valide : le circuit avance, le résultat est validé et journalisé")
    void valider() {
        ResultatMesure soumis = resultat(StatutResultat.SOUMIS, "96");

        ResultatDto valide = service.valider(soumis.getId(), new DecisionSaisie("Conforme"));

        verify(processus).exigerPilote(PROCESSUS);
        verify(circuit).valider(eq(soumis.getId()), any());
        assertThat(valide.statut()).isEqualTo(StatutResultat.VALIDE);
        assertThat(soumis.getValideParId()).isEqualTo("utilisateur");
        verify(journal).action(any(), eq(ActionJournal.VALIDATION), eq("statut"), any(), any());
        verify(moteur).recalculerIndicateur(indicateur.getId());
    }

    @Test
    @DisplayName("Qui n'est pas pilote ne valide pas : le circuit n'est même pas sollicité")
    void valider_reserve_au_pilote() {
        ResultatMesure soumis = resultat(StatutResultat.SOUMIS, "96");
        doThrow(new BusinessException("réservé", HttpStatus.FORBIDDEN)).when(processus).exigerPilote(PROCESSUS);

        assertThatThrownBy(() -> service.valider(soumis.getId(), null)).isInstanceOf(BusinessException.class);
        verify(circuit, never()).valider(any(), any());
    }

    @Test
    @DisplayName("Un rejet exige son motif, puis renvoie le résultat à son auteur")
    void rejeter() {
        ResultatMesure soumis = resultat(StatutResultat.SOUMIS, "96");

        assertThatThrownBy(() -> service.rejeter(soumis.getId(), new DecisionSaisie("  "))).hasMessageContaining("motif");
        verify(circuit, never()).rejeter(any(), any());

        ResultatDto rejete = service.rejeter(soumis.getId(), new DecisionSaisie("Valeur à recouper avec la GMAO"));
        assertThat(rejete.statut()).isEqualTo(StatutResultat.REJETE);
        assertThat(rejete.motifRejet()).isEqualTo("Valeur à recouper avec la GMAO");
    }

    @Test
    @DisplayName("Une décision reçue du circuit s'applique au résultat soumis, et une seule fois")
    void decision_recue_du_circuit() {
        ResultatMesure soumis = resultat(StatutResultat.SOUMIS, "96");

        service.surDecisionDuCircuit(soumis.getId(), "APPROVED", null, "pilote-1", "Awa Ouédraogo");
        assertThat(soumis.getStatut()).isEqualTo(StatutResultat.VALIDE);
        assertThat(soumis.getValideParNom()).isEqualTo("Awa Ouédraogo");

        service.surDecisionDuCircuit(soumis.getId(), "REJECTED", "trop tard", "pilote-1", "Awa Ouédraogo");
        assertThat(soumis.getStatut()).isEqualTo(StatutResultat.VALIDE);
        verify(depot).save(soumis);
    }

    // ------------------------------------------------------------------ onglet « À saisir »

    @Test
    @DisplayName("À saisir : les périodes échues sans résultat validé, avec la dernière valeur validée")
    void a_saisir() {
        PeriodeMesure avant = periode(LocalDate.now().minusMonths(2).withDayOfMonth(1), "Avant");
        ResultatMesure valide = ResultatMesure.builder().periodeMesureId(avant.getId()).valeur(new BigDecimal("97"))
                .statut(StatutResultat.VALIDE).build();
        when(indicateursLus.findAllByDirectionIdAndStructureIdAndActifTrueOrderByCodeAsc(DIRECTION, PROCESSUS))
                .thenReturn(List.of(indicateur));
        when(periodes.findAllByIndicateurIdOrderByDateDebutAsc(indicateur.getId())).thenReturn(List.of(avant, periodeEchue));
        when(depot.findAllByPeriodeMesureIdIn(anyCollection())).thenReturn(List.of(valide));

        List<PeriodeASaisirDto> lignes = service.aSaisir(PROCESSUS);

        assertThat(lignes).singleElement().satisfies(l -> {
            assertThat(l.periodeId()).isEqualTo(periodeEchue.getId());
            assertThat(l.valeurPrecedente()).isEqualByComparingTo("97");
            assertThat(l.resultatId()).isNull();
        });
    }
}
