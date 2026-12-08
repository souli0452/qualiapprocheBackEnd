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
import com.qualiapproche.planification.pilotage.notification.Cloche;
import com.qualiapproche.planification.pilotage.objectif.Objectif;
import com.qualiapproche.planification.pilotage.objectif.ObjectifRepository;
import com.qualiapproche.planification.pilotage.parametrage.CodesPilotage;
import com.qualiapproche.planification.pilotage.parametrage.UniteMesure;
import com.qualiapproche.planification.pilotage.parametrage.UniteMesureRepository;
import com.qualiapproche.planification.pilotage.processus.ProcessusService;
import com.qualiapproche.planification.pilotage.processus.RoleSurLeProcessus;
import com.qualiapproche.planification.pilotage.habilitation.Habilitations;
import feign.FeignException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.inOrder;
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
    private final Habilitations habilitations = mock(Habilitations.class);
    private final TitulaireDesResultats titulaires = mock(TitulaireDesResultats.class);
    private final Cloche cloche = mock(Cloche.class);
    private final ResultatService service = new ResultatService(depot, periodes, indicateursLus, indicateurs, objectifs,
            exercicesLus, exercices, unites, piecesLues, pieces, circuit, processus, journal, historique, moteur,
            habilitations, titulaires, cloche);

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
        when(depot.findAllByPeriodeMesureIdOrderByNumeroVersionAsc(any())).thenReturn(List.of());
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
                .structureId(PROCESSUS).valeur(new BigDecimal(valeur)).statut(statut).saisiParId("utilisateur").numeroVersion(1).build();
        r.setId(UUID.randomUUID());
        r.setDirectionId(DIRECTION);
        when(depot.findById(r.getId())).thenReturn(Optional.of(r));
        when(depot.findAllByPeriodeMesureIdOrderByNumeroVersionAsc(periodeEchue.getId())).thenReturn(List.of(r));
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
        verify(circuit, never()).ouvrir(any(), anyString(), any(), anyString(), anyString(), any());
    }

    @Test
    @DisplayName("Soumettre ouvre le circuit dans la structure du processus, avec une référence lisible")
    void soumettre_ouvre_le_circuit() {
        ResultatMesure brouillon = resultat(StatutResultat.BROUILLON, "96");
        WorkflowSummaryDto resume = new WorkflowSummaryDto();
        resume.setId(UUID.randomUUID());
        when(circuit.circuitAOuvrir("RESULTAT_MESURE")).thenReturn(resume);
        when(habilitations.titulaireDesDecisions(PROCESSUS)).thenReturn("pilote-nomme");

        ResultatDto soumis = service.soumettre(brouillon.getId());

        assertThat(soumis.statut()).isEqualTo(StatutResultat.SOUMIS);
        verify(circuit).ouvrir(brouillon.getId(), "RESULTAT_MESURE", resume.getId(), "IND-GSI-01 · Mois passé",
                PROCESSUS.toString(), "pilote-nomme");
        verify(journal).action(any(), eq(ActionJournal.SOUMISSION), eq("valeur"), any(), eq("96"));
    }

    @Test
    @DisplayName("Un agent responsable de la mesure soumet : le dossier va à son pilote, et non à lui")
    void l_agent_soumet_pour_son_pilote() {
        when(processus.estPiloteOuCopilote(PROCESSUS)).thenReturn(false);
        indicateur.setResponsableMesureId("utilisateur");
        ResultatMesure brouillon = resultat(StatutResultat.BROUILLON, "96");
        WorkflowSummaryDto resume = new WorkflowSummaryDto();
        resume.setId(UUID.randomUUID());
        when(circuit.circuitAOuvrir("RESULTAT_MESURE")).thenReturn(resume);
        when(habilitations.titulaireDesDecisions(PROCESSUS)).thenReturn("pilote-nomme");

        assertThat(service.soumettre(brouillon.getId()).statut()).isEqualTo(StatutResultat.SOUMIS);
        verify(circuit).ouvrir(eq(brouillon.getId()), any(), any(), any(), eq(PROCESSUS.toString()), eq("pilote-nomme"));
    }

    @Test
    @DisplayName("En transition, un processus sans équipe ouvre son circuit avec pour titulaire le porteur du rôle PILOTE")
    void soumettre_en_transition() {
        ResultatMesure brouillon = resultat(StatutResultat.BROUILLON, "96");
        WorkflowSummaryDto resume = new WorkflowSummaryDto();
        resume.setId(UUID.randomUUID());
        when(circuit.circuitAOuvrir("RESULTAT_MESURE")).thenReturn(resume);
        when(habilitations.titulaireDesDecisions(PROCESSUS)).thenReturn("porteur-du-role");

        service.soumettre(brouillon.getId());

        verify(circuit).ouvrir(eq(brouillon.getId()), any(), any(), any(), any(), eq("porteur-du-role"));
    }

    @Test
    @DisplayName("L'annuaire injoignable à la soumission : 503, rien n'est soumis")
    void soumettre_annuaire_injoignable() {
        ResultatMesure brouillon = resultat(StatutResultat.BROUILLON, "96");
        WorkflowSummaryDto resume = new WorkflowSummaryDto();
        resume.setId(UUID.randomUUID());
        when(circuit.circuitAOuvrir("RESULTAT_MESURE")).thenReturn(resume);
        when(habilitations.titulaireDesDecisions(PROCESSUS)).thenThrow(mock(FeignException.ServiceUnavailable.class));

        assertThatThrownBy(() -> service.soumettre(brouillon.getId()))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        verify(circuit, never()).ouvrir(any(), any(), any(), any(), any(), any());
        assertThat(brouillon.getStatut()).isEqualTo(StatutResultat.BROUILLON);
    }

    @Test
    @DisplayName("Sans pilote nommé hors transition, rien n'est soumis : personne ne pourrait décider")
    void soumettre_sans_pilote() {
        ResultatMesure brouillon = resultat(StatutResultat.BROUILLON, "96");
        when(habilitations.titulaireDesDecisions(PROCESSUS))
                .thenThrow(new BusinessException("pas de pilote nommé", HttpStatus.CONFLICT));

        assertThatThrownBy(() -> service.soumettre(brouillon.getId())).hasMessageContaining("pilote nommé");
        verify(circuit, never()).ouvrir(any(), any(), any(), any(), any(), any());
        assertThat(brouillon.getStatut()).isEqualTo(StatutResultat.BROUILLON);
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
    @DisplayName("Dossier en retard d'un changement de pilote : le titulaire est reporté, puis la décision passe")
    void valider_apres_un_report_manque() {
        ResultatMesure soumis = resultat(StatutResultat.SOUMIS, "96");
        when(habilitations.titulaireConnu(PROCESSUS)).thenReturn(Optional.of("utilisateur"));
        when(titulaires.designer(soumis.getId(), "utilisateur")).thenReturn(true);
        doThrow(mock(FeignException.Forbidden.class)).doNothing().when(circuit).valider(eq(soumis.getId()), any());

        ResultatDto valide = service.valider(soumis.getId(), null);

        verify(titulaires).designer(soumis.getId(), "utilisateur");
        verify(circuit, times(2)).valider(eq(soumis.getId()), any());
        assertThat(valide.statut()).isEqualTo(StatutResultat.VALIDE);
    }

    @Test
    @DisplayName("Refus du circuit pour qui n'est pas le pilote nommé : rien n'est reporté, le refus est dit")
    void refus_du_circuit_sans_report() {
        ResultatMesure soumis = resultat(StatutResultat.SOUMIS, "96");
        when(habilitations.titulaireConnu(PROCESSUS)).thenReturn(Optional.of("pilote-nomme"));
        doThrow(mock(FeignException.Forbidden.class)).when(circuit).valider(eq(soumis.getId()), any());

        assertThatThrownBy(() -> service.valider(soumis.getId(), null))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        verify(titulaires, never()).designer(any(), any());
        assertThat(soumis.getStatut()).isEqualTo(StatutResultat.SOUMIS);
    }

    private WorkflowSummaryDto circuitOuvrable() {
        WorkflowSummaryDto resume = new WorkflowSummaryDto();
        resume.setId(UUID.randomUUID());
        when(circuit.circuitAOuvrir("RESULTAT_MESURE")).thenReturn(resume);
        when(habilitations.titulaireDesDecisions(PROCESSUS)).thenReturn("utilisateur");
        return resume;
    }

    // ------------------------------------------------------------------ auto-validation (note, question 2)

    @Test
    @DisplayName("Le pilote enregistre et valide d'un geste : VALIDE sans circuit, trace « auto-validé », calcul relancé")
    void enregistrer_et_valider() {
        ResultatDto valide = service.enregistrerEtValider(periodeEchue.getId(), new ResultatSaisie(new BigDecimal("97"), null, null));

        assertThat(valide.statut()).isEqualTo(StatutResultat.VALIDE);
        assertThat(valide.autoValide()).isTrue();
        assertThat(valide.valideParId()).isEqualTo("utilisateur");
        verify(processus).exigerPilote(PROCESSUS);
        verify(journal).action(any(), eq(ActionJournal.AUTO_VALIDATION), eq("statut"), any(), eq(StatutResultat.VALIDE));
        verify(moteur).recalculerIndicateur(indicateur.getId());
        verify(circuit, never()).ouvrir(any(), any(), any(), any(), any(), any());
        verify(circuit, never()).valider(any(), any());
    }

    @Test
    @DisplayName("Auto-validation : la preuve reste obligatoire")
    void enregistrer_et_valider_sans_preuve() {
        indicateur.setPreuveObligatoire(true);

        assertThatThrownBy(() -> service.enregistrerEtValider(periodeEchue.getId(), new ResultatSaisie(BigDecimal.TEN, null, null)))
                .hasMessageContaining("pièce justificative");
        verify(moteur, never()).recalculerIndicateur(any());
    }

    @Test
    @DisplayName("Enregistrer et valider est réservé au pilote : le copilote soumet")
    void enregistrer_et_valider_reserve_au_pilote() {
        doThrow(new BusinessException("réservé", HttpStatus.FORBIDDEN)).when(processus).exigerPilote(PROCESSUS);

        assertThatThrownBy(() -> service.enregistrerEtValider(periodeEchue.getId(), new ResultatSaisie(BigDecimal.TEN, null, null)))
                .isInstanceOf(BusinessException.class);
        verify(depot, never()).save(any());
    }

    @Test
    @DisplayName("Le responsable qualité saisit sans être pilote ; il soumet, le pilote décide")
    void le_responsable_qualite_saisit() {
        when(processus.estPiloteOuCopilote(PROCESSUS)).thenReturn(false);
        when(processus.porteeGlobale()).thenReturn(true);

        assertThat(service.saisir(periodeEchue.getId(), new ResultatSaisie(BigDecimal.TEN, null, null)).statut())
                .isEqualTo(StatutResultat.BROUILLON);
    }

    // ------------------------------------------------------------------ rectification (note, question 1)

    private ResultatMesure demande(ResultatMesure remplacee, StatutResultat statut) {
        ResultatMesure d = ResultatMesure.builder().periodeMesureId(remplacee.getPeriodeMesureId())
                .indicateurId(remplacee.getIndicateurId()).structureId(PROCESSUS).valeur(new BigDecimal("93")).statut(statut)
                .saisiParId("demandeur").rectifieId(remplacee.getId()).motifRectification("Erreur de report").numeroVersion(2).build();
        d.setId(UUID.randomUUID());
        d.setDirectionId(DIRECTION);
        when(depot.findById(d.getId())).thenReturn(Optional.of(d));
        return d;
    }

    @Test
    @DisplayName("Demander une rectification : une version 2 en brouillon ; la valeur validée n'est pas touchée et compte encore")
    void demander_une_rectification() {
        ResultatMesure v1 = resultat(StatutResultat.VALIDE, "96");

        ResultatDto demande = service.demanderRectification(v1.getId(), new RectificationSaisie(new BigDecimal("93"), "Erreur de report", null, null));

        assertThat(demande.statut()).isEqualTo(StatutResultat.BROUILLON);
        assertThat(demande.numeroVersion()).isEqualTo(2);
        assertThat(demande.rectifieId()).isEqualTo(v1.getId());
        assertThat(demande.motifRectification()).isEqualTo("Erreur de report");
        assertThat(v1.getStatut()).isEqualTo(StatutResultat.VALIDE);
        assertThat(v1.getValeur()).isEqualByComparingTo("96");
        verify(moteur, never()).recalculerIndicateur(any());
    }

    @Test
    @DisplayName("La rectification exige son motif, et ne porte que sur un résultat validé")
    void rectification_refusee() {
        ResultatMesure v1 = resultat(StatutResultat.VALIDE, "96");
        assertThatThrownBy(() -> service.demanderRectification(v1.getId(), new RectificationSaisie(BigDecimal.ONE, " ", null, null)))
                .hasMessageContaining("motif");

        ResultatMesure soumis = resultat(StatutResultat.SOUMIS, "96");
        assertThatThrownBy(() -> service.demanderRectification(soumis.getId(), new RectificationSaisie(BigDecimal.ONE, "x", null, null)))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    @DisplayName("Une valeur validée ne se ressaisit pas : on demande sa rectification")
    void valide_ne_se_ressaisit_pas() {
        resultat(StatutResultat.VALIDE, "96");

        assertThatThrownBy(() -> service.saisir(periodeEchue.getId(), new ResultatSaisie(BigDecimal.TEN, null, null)))
                .hasMessageContaining("rectification");
    }

    @Test
    @DisplayName("Soumise par le copilote, la demande va au pilote ; l'ancienne version passe EN_RECTIFICATION")
    void soumettre_une_rectification() {
        ResultatMesure v1 = resultat(StatutResultat.VALIDE, "96");
        ResultatMesure v2 = demande(v1, StatutResultat.BROUILLON);
        circuitOuvrable();
        when(habilitations.titulaireDesDecisions(PROCESSUS)).thenReturn("pilote-nomme");

        ResultatDto soumise = service.soumettre(v2.getId());

        assertThat(soumise.statut()).isEqualTo(StatutResultat.SOUMIS);
        assertThat(soumise.decisionQualite()).isFalse();
        assertThat(v1.getStatut()).isEqualTo(StatutResultat.EN_RECTIFICATION);
        verify(circuit).ouvrir(eq(v2.getId()), any(), any(), eq("IND-GSI-01 · Mois passé · rectification v2"), any(), eq("pilote-nomme"));
    }

    @Test
    @DisplayName("Soumise par le pilote, la demande revient au responsable qualité : pas de titulaire à l'ouverture")
    void le_pilote_demande() {
        ResultatMesure v1 = resultat(StatutResultat.VALIDE, "96");
        ResultatMesure v2 = demande(v1, StatutResultat.BROUILLON);
        circuitOuvrable();
        when(habilitations.estPilote(PROCESSUS, "demandeur")).thenReturn(true);

        assertThat(service.soumettre(v2.getId()).decisionQualite()).isTrue();
        verify(circuit).ouvrir(eq(v2.getId()), any(), any(), any(), any(), eq(null));
    }

    @Test
    @DisplayName("Acceptée : la demande devient la version validée, l'ancienne passe à RECTIFIE, le calcul est relancé")
    void accepter_une_rectification() {
        ResultatMesure v1 = resultat(StatutResultat.EN_RECTIFICATION, "96");
        ResultatMesure v2 = demande(v1, StatutResultat.SOUMIS);

        ResultatDto validee = service.valider(v2.getId(), null);

        assertThat(validee.statut()).isEqualTo(StatutResultat.VALIDE);
        assertThat(v1.getStatut()).isEqualTo(StatutResultat.RECTIFIE);
        InOrder ordre = inOrder(depot);
        ordre.verify(depot).saveAndFlush(v1);
        ordre.verify(depot).save(v2);
        verify(journal).action(any(), eq(ActionJournal.RECTIFICATION), eq("valeur"), eq("96"), eq("93"));
        verify(moteur).recalculerIndicateur(indicateur.getId());
    }

    @Test
    @DisplayName("Refusée : l'ancienne version redevient VALIDE, la demande reste au dossier avec son motif")
    void refuser_une_rectification() {
        ResultatMesure v1 = resultat(StatutResultat.EN_RECTIFICATION, "96");
        ResultatMesure v2 = demande(v1, StatutResultat.SOUMIS);

        service.rejeter(v2.getId(), new DecisionSaisie("Valeur d'origine confirmée par la GMAO"));

        assertThat(v1.getStatut()).isEqualTo(StatutResultat.VALIDE);
        assertThat(v2.getStatut()).isEqualTo(StatutResultat.RECTIFICATION_REFUSEE);
        assertThat(v2.getMotifRejet()).isEqualTo("Valeur d'origine confirmée par la GMAO");
        verify(moteur, never()).recalculerIndicateur(any());
    }

    @Test
    @DisplayName("Demandée par le pilote : le pilote n'en décide pas, le responsable qualité si, et se désigne titulaire")
    void decision_qualite() {
        ResultatMesure v1 = resultat(StatutResultat.EN_RECTIFICATION, "96");
        ResultatMesure v2 = demande(v1, StatutResultat.SOUMIS);
        v2.setDecisionQualite(true);

        assertThatThrownBy(() -> service.valider(v2.getId(), null))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        verify(circuit, never()).valider(any(), any());

        when(processus.porteeGlobale()).thenReturn(true);
        assertThat(service.valider(v2.getId(), null).statut()).isEqualTo(StatutResultat.VALIDE);
        verify(titulaires).designer(v2.getId(), "utilisateur");
        verify(processus, never()).exigerPilote(any());
    }

    @Test
    @DisplayName("Le responsable qualité ne décide pas d'une rectification qu'il aurait lui-même demandée")
    void pas_juge_et_partie() {
        ResultatMesure v1 = resultat(StatutResultat.EN_RECTIFICATION, "96");
        ResultatMesure v2 = demande(v1, StatutResultat.SOUMIS);
        v2.setDecisionQualite(true);
        v2.setSaisiParId("utilisateur");
        when(processus.porteeGlobale()).thenReturn(true);

        assertThatThrownBy(() -> service.valider(v2.getId(), null)).isInstanceOf(BusinessException.class);
    }

    // ------------------------------------------------------------------ double validation

    private void doubleValidation() {
        indicateur.setDoubleValidation(true);
        indicateur.setAutoriteValidationId("dg");
    }

    /** L'appelant (« utilisateur ») est l'autorité choisie sur l'indicateur. */
    private void jeSuisLAutorite() {
        indicateur.setDoubleValidation(true);
        indicateur.setAutoriteValidationId("utilisateur");
    }

    @Test
    @DisplayName("Double validation : validé par le pilote, le résultat attend l'autorité, qu'on prévient ; il ne compte pas encore")
    void double_validation_le_pilote_valide() {
        doubleValidation();
        ResultatMesure soumis = resultat(StatutResultat.SOUMIS, "96");

        ResultatDto apres = service.valider(soumis.getId(), null);

        assertThat(apres.statut()).isEqualTo(StatutResultat.A_CONFIRMER);
        assertThat(apres.valideParId()).isEqualTo("utilisateur");
        verify(moteur, never()).recalculerIndicateur(any());
        verify(cloche).sonner(eq("dg"), anyString(), eq("PILOTAGE_RESULTAT_A_CONFIRMER"), anyString(), anyString(), eq(PROCESSUS),
                eq(soumis.getId().toString()), eq("RESULTAT_MESURE"));
    }

    @Test
    @DisplayName("L'autorité confirme : le résultat compte, avec le nom de qui a confirmé")
    void confirmer() {
        jeSuisLAutorite();
        ResultatMesure aConfirmer = resultat(StatutResultat.A_CONFIRMER, "96");
        aConfirmer.setValideParId("pilote");

        ResultatDto confirme = service.confirmer(aConfirmer.getId(), null);

        assertThat(confirme.statut()).isEqualTo(StatutResultat.VALIDE);
        assertThat(confirme.valideParId()).isEqualTo("pilote");
        assertThat(aConfirmer.getConfirmeParId()).isEqualTo("utilisateur");
        verify(journal).action(any(), eq(ActionJournal.CONFIRMATION), eq("statut"), eq(StatutResultat.A_CONFIRMER), eq(StatutResultat.VALIDE));
        verify(moteur).recalculerIndicateur(indicateur.getId());
    }

    @Test
    @DisplayName("Seule l'autorité choisie sur l'indicateur confirme ; et pas le pilote qui a validé")
    void confirmer_reserve_a_l_autorite() {
        doubleValidation();
        ResultatMesure aConfirmer = resultat(StatutResultat.A_CONFIRMER, "96");
        aConfirmer.setValideParId("utilisateur");

        assertThatThrownBy(() -> service.confirmer(aConfirmer.getId(), null))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        jeSuisLAutorite();
        assertThatThrownBy(() -> service.confirmer(aConfirmer.getId(), null)).hasMessageContaining("comme pilote");
        verify(moteur, never()).recalculerIndicateur(any());
    }

    @Test
    @DisplayName("L'autorité retrouve les résultats qui attendent sa confirmation, et peut les lire sans être du processus")
    void mes_confirmations() {
        jeSuisLAutorite();
        ResultatMesure aConfirmer = resultat(StatutResultat.A_CONFIRMER, "96");
        when(indicateursLus.findAllByDirectionIdAndAutoriteValidationIdOrderByCodeAsc(DIRECTION, "utilisateur"))
                .thenReturn(List.of(indicateur));
        when(depot.findAllByIndicateurIdInAndStatutIn(any(), any())).thenReturn(List.of(aConfirmer));
        doThrow(new BusinessException("réservé", HttpStatus.FORBIDDEN)).when(processus).exigerAcces(PROCESSUS);

        assertThat(service.mesConfirmations()).extracting(ResultatDto::id).containsExactly(aConfirmer.getId());
        assertThatCode(() -> service.lire(aConfirmer.getId())).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("L'autorité renvoie au pilote : motif exigé, validation défaite, nouveau circuit chez le pilote, pilote prévenu")
    void renvoyer_au_pilote() {
        jeSuisLAutorite();
        ResultatMesure aConfirmer = resultat(StatutResultat.A_CONFIRMER, "96");
        aConfirmer.setValideParId("pilote");
        circuitOuvrable();
        when(habilitations.titulaireDesDecisions(PROCESSUS)).thenReturn("pilote");

        assertThatThrownBy(() -> service.renvoyerAuPilote(aConfirmer.getId(), new DecisionSaisie(" "))).hasMessageContaining("motif");

        ResultatDto renvoye = service.renvoyerAuPilote(aConfirmer.getId(), new DecisionSaisie("Valeur à justifier"));

        assertThat(renvoye.statut()).isEqualTo(StatutResultat.SOUMIS);
        assertThat(renvoye.motifRejet()).isEqualTo("Valeur à justifier");
        assertThat(renvoye.valideParId()).isNull();
        verify(circuit).ouvrir(eq(aConfirmer.getId()), any(), any(), anyString(), any(), eq("pilote"));
        verify(journal).action(any(), eq(ActionJournal.RENVOI), eq("motif"), any(), eq("Valeur à justifier"));
        verify(cloche).sonner(eq("pilote"), anyString(), eq("PILOTAGE_RESULTAT_RENVOYE"), anyString(), anyString(), any(), any(), any());
        verify(moteur, never()).recalculerIndicateur(any());
    }

    @Test
    @DisplayName("Double validation : « Enregistrer et valider » du pilote vaut sa validation, puis l'autorité confirme")
    void double_validation_auto_validation() {
        doubleValidation();

        ResultatDto apres = service.enregistrerEtValider(periodeEchue.getId(), new ResultatSaisie(new BigDecimal("97"), null, null));

        assertThat(apres.statut()).isEqualTo(StatutResultat.A_CONFIRMER);
        assertThat(apres.autoValide()).isTrue();
        verify(moteur, never()).recalculerIndicateur(any());
    }

    @Test
    @DisplayName("Double validation d'une rectification : l'ancienne valeur compte jusqu'à la confirmation, puis est remplacée")
    void double_validation_rectification() {
        doubleValidation();
        ResultatMesure v1 = resultat(StatutResultat.EN_RECTIFICATION, "96");
        ResultatMesure v2 = demande(v1, StatutResultat.SOUMIS);

        service.valider(v2.getId(), null);
        assertThat(v2.getStatut()).isEqualTo(StatutResultat.A_CONFIRMER);
        assertThat(v1.getStatut()).isEqualTo(StatutResultat.EN_RECTIFICATION);
        assertThat(v2.estCourant()).isFalse();

        v2.setValideParId("pilote");  // l'autorité est une autre personne que le pilote
        jeSuisLAutorite();
        service.confirmer(v2.getId(), null);
        assertThat(v1.getStatut()).isEqualTo(StatutResultat.RECTIFIE);
        assertThat(v2.getStatut()).isEqualTo(StatutResultat.VALIDE);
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
        when(habilitations.titulaireConnu(PROCESSUS)).thenReturn(Optional.of("pilote-1"));

        service.surDecisionDuCircuit(soumis.getId(), "APPROVED", null, "pilote-1", "Awa Ouédraogo");
        assertThat(soumis.getStatut()).isEqualTo(StatutResultat.VALIDE);
        assertThat(soumis.getValideParNom()).isEqualTo("Awa Ouédraogo");

        service.surDecisionDuCircuit(soumis.getId(), "REJECTED", "trop tard", "pilote-1", "Awa Ouédraogo");
        assertThat(soumis.getStatut()).isEqualTo(StatutResultat.VALIDE);
        verify(depot).save(soumis);
    }

    @Test
    @DisplayName("Une décision reçue du circuit d'un autre que le pilote du processus est ignorée")
    void decision_du_circuit_d_un_autre_que_le_pilote() {
        ResultatMesure soumis = resultat(StatutResultat.SOUMIS, "96");
        when(habilitations.titulaireConnu(PROCESSUS)).thenReturn(Optional.of("pilote"));

        assertThatCode(() -> service.surDecisionDuCircuit(soumis.getId(), "APPROVED", null, "copilote", "Copilote")).doesNotThrowAnyException();
        service.surDecisionDuCircuit(soumis.getId(), "REJECTED", "non", "copilote", "Copilote");
        service.surDecisionDuCircuit(soumis.getId(), "APPROVED", null, null, null);

        assertThat(soumis.getStatut()).isEqualTo(StatutResultat.SOUMIS);
        assertThat(soumis.getValideParId()).isNull();
        verify(depot, never()).save(any());
        verify(moteur, never()).recalculerIndicateur(any());
    }

    @Test
    @DisplayName("En transition, la décision du porteur unique du rôle PILOTE, titulaire du dossier, est reçue du circuit")
    void decision_du_circuit_en_transition() {
        ResultatMesure soumis = resultat(StatutResultat.SOUMIS, "96");
        when(habilitations.titulaireConnu(PROCESSUS)).thenReturn(Optional.of("porteur-du-role"));

        service.surDecisionDuCircuit(soumis.getId(), "APPROVED", null, "autre-porteur", "Autre");
        assertThat(soumis.getStatut()).isEqualTo(StatutResultat.SOUMIS);

        service.surDecisionDuCircuit(soumis.getId(), "APPROVED", null, "porteur-du-role", "Porteur");
        assertThat(soumis.getStatut()).isEqualTo(StatutResultat.VALIDE);
        assertThat(soumis.getValideParId()).isEqualTo("porteur-du-role");
    }

    @Test
    @DisplayName("Rectification demandée par le pilote : le circuit n'en reçoit pas la décision du demandeur, mais celle du responsable qualité")
    void decision_qualite_recue_du_circuit() {
        ResultatMesure v1 = resultat(StatutResultat.EN_RECTIFICATION, "96");
        ResultatMesure v2 = demande(v1, StatutResultat.SOUMIS);
        v2.setDecisionQualite(true);
        when(habilitations.estPilote(PROCESSUS, "demandeur")).thenReturn(true);

        service.surDecisionDuCircuit(v2.getId(), "APPROVED", null, "demandeur", "Le pilote");
        assertThat(v2.getStatut()).isEqualTo(StatutResultat.SOUMIS);
        assertThat(v1.getStatut()).isEqualTo(StatutResultat.EN_RECTIFICATION);

        service.surDecisionDuCircuit(v2.getId(), "APPROVED", null, "rq", "Responsable qualité");
        assertThat(v2.getStatut()).isEqualTo(StatutResultat.VALIDE);
        assertThat(v2.getValideParId()).isEqualTo("rq");
        assertThat(v1.getStatut()).isEqualTo(StatutResultat.RECTIFIE);
    }

    @Test
    @DisplayName("Demandée par le pilote, soumise par le copilote : la rectification revient quand même au responsable qualité")
    void rectification_du_pilote_soumise_par_le_copilote() {
        ResultatMesure v1 = resultat(StatutResultat.VALIDE, "96");
        ResultatMesure v2 = demande(v1, StatutResultat.BROUILLON);
        v2.setSaisiParId("pilote");
        circuitOuvrable();
        // L'appelant (« utilisateur ») est copilote ; le demandeur est le pilote.
        when(habilitations.monRoleSur(PROCESSUS)).thenReturn(Optional.of(RoleSurLeProcessus.COPILOTE));
        when(habilitations.estPilote(PROCESSUS, "pilote")).thenReturn(true);

        assertThat(service.soumettre(v2.getId()).decisionQualite()).isTrue();
        verify(circuit).ouvrir(eq(v2.getId()), any(), any(), any(), any(), eq(null));

        // Le pilote ne la valide pas lui-même depuis l'écran du circuit.
        service.surDecisionDuCircuit(v2.getId(), "APPROVED", null, "pilote", "Le pilote");
        assertThat(v2.getStatut()).isEqualTo(StatutResultat.SOUMIS);
        verify(moteur, never()).recalculerIndicateur(any());
    }

    @Test
    @DisplayName("Le pilote qui valide le résultat qu'il a saisi porte la trace « auto-validé » ; celui d'un autre, non")
    void validation_de_sa_propre_saisie() {
        ResultatMesure lePropre = resultat(StatutResultat.SOUMIS, "96");
        assertThat(service.valider(lePropre.getId(), null).autoValide()).isTrue();

        ResultatMesure celuiDUnAutre = resultat(StatutResultat.SOUMIS, "96");
        celuiDUnAutre.setSaisiParId("copilote");
        assertThat(service.valider(celuiDUnAutre.getId(), null).autoValide()).isFalse();
        assertThat(celuiDUnAutre.getValideParId()).isEqualTo("utilisateur");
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
