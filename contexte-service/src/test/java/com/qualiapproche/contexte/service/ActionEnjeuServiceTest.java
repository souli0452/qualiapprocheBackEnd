package com.qualiapproche.contexte.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.contexte.Connexion;
import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.dto.ActionEnjeuDto;
import com.qualiapproche.contexte.dto.ActionSaisie;
import com.qualiapproche.contexte.dto.ReportSaisie;
import com.qualiapproche.contexte.dto.SuiviActionSaisie;
import com.qualiapproche.contexte.entities.ActionEnjeu;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.PlanTraitement;
import com.qualiapproche.contexte.entities.StructureConcernee;
import com.qualiapproche.contexte.enumeration.FrequenceSuivi;
import com.qualiapproche.contexte.enumeration.MethodeVerification;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.StrategieReponse;
import com.qualiapproche.contexte.enumeration.TypeActionEnjeu;
import com.qualiapproche.contexte.numerotation.Numerotation;
import com.qualiapproche.contexte.repository.ActionEnjeuRepository;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.repository.PlanTraitementRepository;
import com.qualiapproche.contexte.repository.PreuveRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ActionEnjeuServiceTest {

    private static final String GESTION = "ENJ_MANAGE";

    private final ActionEnjeuRepository depot = mock(ActionEnjeuRepository.class);
    private final EnjeuRepository enjeux = mock(EnjeuRepository.class);
    private final PlanTraitementRepository plans = mock(PlanTraitementRepository.class);
    private final PermissionChecker perm = mock(PermissionChecker.class);
    private final AccesAuxEnjeux acces = new AccesAuxEnjeux(enjeux, perm);
    private final EnjeuService registre = mock(EnjeuService.class);
    private final Organisme organisme = mock(Organisme.class);
    private final Numerotation numerotation = mock(Numerotation.class);
    private final CircuitDesActions circuit = mock(CircuitDesActions.class);
    private final CircuitDesEnjeux circuitDeLEnjeu = mock(CircuitDesEnjeux.class);
    private final Preuves preuves = mock(Preuves.class);
    private final PreuveRepository jointes = mock(PreuveRepository.class);
    private final Journal journal = mock(Journal.class);
    private final ActionEnjeuService service = new ActionEnjeuService(depot, enjeux, plans, acces, registre, organisme, numerotation,
            circuit, circuitDeLEnjeu, preuves, new PresentationDesActions(jointes, acces), journal);

    private Enjeu enjeu;
    private ActionEnjeu action;
    private PlanTraitement plan;

    @BeforeEach
    void preparer() {
        Connexion.en(Fiches.DIRECTION, null);
        enjeu = Fiches.evalue(Priorite.MOYENNE);
        enjeu.setResponsableId("utilisateur");
        enjeu.setStatut(StatutEnjeu.EN_TRAITEMENT);
        plan = Fiches.plan(enjeu, StrategieReponse.S_ADAPTER);
        action = Fiches.action(enjeu);
        when(enjeux.findByIdAndDirectionId(enjeu.getId(), Fiches.DIRECTION)).thenReturn(Optional.of(enjeu));
        when(enjeux.findById(enjeu.getId())).thenReturn(Optional.of(enjeu));
        when(enjeux.verrouiller(enjeu.getId())).thenReturn(Optional.of(enjeu));
        when(plans.findByEnjeuId(enjeu.getId())).thenReturn(Optional.of(plan));
        when(depot.findById(action.getId())).thenReturn(Optional.of(action));
        when(depot.save(any())).thenAnswer(i -> i.getArgument(0));
        when(depot.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        when(numerotation.action(any())).thenReturn("A-2026-001");
        when(organisme.exigerPersonne(any())).thenReturn("Issa Koné");
        when(organisme.exigerProcessus(any())).thenAnswer(i -> new StructureConcernee(i.getArgument(0), "GFC", "Gestion financière"));
    }

    @AfterEach
    void fermer() {
        Connexion.fermer();
    }

    private void engagee() {
        action.setStatut(StatutAction.A_REALISER);
        action.setNumero("A-2026-001");
    }

    private static ActionSaisie saisie(LocalDate debut, LocalDate echeance, String critere) {
        return new ActionSaisie("Former les équipes", "Deux sessions", TypeActionEnjeu.FORMATION, UUID.randomUUID(), null,
                UUID.randomUUID(), null, debut, echeance, "2 jours-homme", null, null, null, critere, null,
                MethodeVerification.TEST, debut.plusMonths(12), "Point mensuel", FrequenceSuivi.MENSUELLE);
    }

    @Test
    @DisplayName("Le plan validé engage chaque brouillon une seule fois (TST-ENJ-105)")
    void engagement() {
        ActionEnjeu dejaEngagee = Fiches.action(enjeu);
        dejaEngagee.setStatut(StatutAction.A_REALISER);
        when(depot.findAllByEnjeuIdOrderByCreatedAtAsc(enjeu.getId())).thenReturn(List.of(action, dejaEngagee));

        service.engagerLePlan(enjeu);

        assertThat(action.getStatut()).isEqualTo(StatutAction.A_REALISER);
        assertThat(action.getNumero()).isEqualTo("A-2026-001");
        verify(circuit).ouvrir(action, enjeu);
        verify(circuit, never()).ouvrir(dejaEngagee, enjeu);
    }

    @Test
    @DisplayName("Une échéance avant le début est refusée ; sans échéance, celle de la priorité s'applique (TST-ENJ-104)")
    void dates() {
        LocalDate debut = LocalDate.of(2027, 3, 15);
        assertThatThrownBy(() -> service.ajouter(enjeu.getId(), saisie(debut, LocalDate.of(2027, 3, 1), "Critère")))
                .hasMessageContaining("précéder son début");

        assertThat(service.ajouter(enjeu.getId(), saisie(debut, null, "Critère")).dateEcheance()).isEqualTo(debut.plusMonths(6));
        assertThat(ActionEnjeuService.echeanceParDefaut(debut, Priorite.HAUTE)).isEqualTo(debut.plusMonths(3));
        assertThat(ActionEnjeuService.echeanceParDefaut(null, Priorite.HAUTE)).isNull();
    }

    @Test
    @DisplayName("Ajoutée pendant le traitement, une action doit être complète et part aussitôt, le responsable qualité prévenu")
    void ajoutEnTraitement() {
        LocalDate debut = LocalDate.now();
        assertThatThrownBy(() -> service.ajouter(enjeu.getId(), saisie(debut, null, null))).hasMessageContaining("Critère d'efficacité");
        verify(circuit, never()).ouvrir(any(), any());

        service.ajouter(enjeu.getId(), saisie(debut, null, "Critère"));

        verify(circuit).ouvrir(any(), eq(enjeu));
        verify(circuitDeLEnjeu).demanderUnCourriel(eq(enjeu.getId()), eq("enjeuPlanModifie"), eq("RESPONSABLE_QUALITE"), any(), any());
        assertThat(plan.getDateEvaluationPrevue()).isEqualTo(debut.plusMonths(12));
    }

    @Test
    @DisplayName("Le responsable de l'enjeu demande l'annulation, la gestion l'accorde sur le même motif")
    void annulation() {
        engagee();
        assertThatThrownBy(() -> service.annuler(action.getId(), " ")).hasMessageContaining("motif");

        service.annuler(action.getId(), "Outil abandonné");
        assertThat(action.getStatut()).isEqualTo(StatutAction.A_REALISER);
        verify(circuit, never()).oublier(any());

        when(perm.detient(GESTION)).thenReturn(true);
        service.annuler(action.getId(), null);
        assertThat(action.getStatut()).isEqualTo(StatutAction.ANNULEE);
        assertThat(action.getMotifAnnulation()).isEqualTo("Outil abandonné");
        verify(circuit).oublier(action.getId());
        verify(registre).informerLeCircuit(enjeu);
    }

    @Test
    @DisplayName("Une échéance se reporte deux fois, pas trois, et entraîne la vérification et l'évaluation du plan")
    void report() {
        engagee();
        LocalDate loin = LocalDate.now().plusYears(1);
        service.reporter(action.getId(), new ReportSaisie(loin, "Fournisseur en retard"));
        assertThat(action.getDateVerificationPrevue()).isEqualTo(loin);
        assertThat(plan.getDateEvaluationPrevue()).isEqualTo(loin);
        service.reporter(action.getId(), new ReportSaisie(loin.plusDays(1), "Encore"));

        assertThatThrownBy(() -> service.reporter(action.getId(), new ReportSaisie(loin.plusDays(2), "Encore")))
                .hasMessageContaining("déjà été reportée 2 fois");
    }

    @Test
    @DisplayName("Le responsable d'une action la suit sans autre droit et sans voir l'enjeu confidentiel ; un tiers ne la trouve pas (TST-ENJ-113, 114)")
    void acces() {
        engagee();
        enjeu.setResponsableId("quelqu'un d'autre");
        enjeu.setConfidentiel(true);
        assertThatThrownBy(() -> service.lire(action.getId())).hasMessageContaining("Aucune action");

        ActionEnjeu sienne = mock(ActionEnjeu.class, org.mockito.Mockito.CALLS_REAL_METHODS);
        when(sienne.estConfieeA("utilisateur")).thenReturn(true);
        sienne.setId(action.getId());
        sienne.setEnjeuId(enjeu.getId());
        sienne.setDirectionId(Fiches.DIRECTION);
        sienne.setStatut(StatutAction.A_REALISER);
        when(depot.findById(action.getId())).thenReturn(Optional.of(sienne));
        ActionEnjeuDto suivie = service.suivre(action.getId(), new SuiviActionSaisie(40, null));
        assertThat(suivie.avancement()).isEqualTo(40);
        assertThat(suivie.enjeuIntitule()).isNull();
        assertThatThrownBy(() -> service.annuler(action.getId(), "Non")).hasMessageContaining("responsable");

        sienne.setDirectionId(UUID.randomUUID());
        assertThatThrownBy(() -> service.lire(action.getId())).hasMessageContaining("Aucune action");
    }

    @Test
    @DisplayName("Une décision du circuit fait avancer l'action, l'enjeu verrouillé d'abord, et redonne ses faits à l'enjeu")
    void decision() {
        engagee();
        action.setStatut(StatutAction.EFFICACITE_A_MESURER);

        service.surDecision(action.getId(), "TERMINE", "SOLDER_L_ACTION", null, Map.of("constatEfficacite", "100 % atteints"));

        assertThat(action.getStatut()).isEqualTo(StatutAction.SOLDEE);
        assertThat(action.getConstatEfficacite()).isEqualTo("100 % atteints");
        assertThat(action.getAvancement()).isEqualTo(100);
        verify(enjeux).verrouiller(enjeu.getId());
        verify(registre).informerLeCircuit(enjeu);

        service.surDecision(action.getId(), "A_REALISER", "EFFICACITE_NON_ATTEINTE", null, Map.of());
        assertThat(action.getStatut()).isEqualTo(StatutAction.SOLDEE);
    }

    @Test
    @DisplayName("Réaffectée dans le circuit, l'action change de responsable")
    void reaffectation() {
        engagee();
        action.setStatut(StatutAction.A_REAFFECTER);
        UUID autre = UUID.randomUUID();
        when(organisme.nomOuRien(autre.toString())).thenReturn("Awa Traoré");

        service.surDecision(action.getId(), "A_REALISER", "REAFFECTER_L_ACTION", null, Map.of("responsableId", autre.toString()));

        assertThat(action.getResponsableId()).isEqualTo(autre);
        assertThat(action.getResponsableNom()).isEqualTo("Awa Traoré");
        verify(circuit).decrire(action, enjeu);
    }

    @Test
    @DisplayName("Rattachée à un autre enjeu, l'action y repart en neuf et s'annule ici en disant où elle est passée (RG-ENJ-165)")
    void rattachement() {
        engagee();
        action.setAvancement(40);
        Enjeu cible = Fiches.evalue(Priorite.MOYENNE);
        cible.setReference("ENJ-2026-009");
        cible.setStatut(StatutEnjeu.PERTINENT);
        when(enjeux.findByIdAndDirectionId(cible.getId(), Fiches.DIRECTION)).thenReturn(Optional.of(cible));
        when(plans.findByEnjeuId(cible.getId())).thenReturn(Optional.of(Fiches.plan(cible, StrategieReponse.S_ADAPTER)));
        when(numerotation.action(any())).thenReturn("A-2026-002");
        assertThatThrownBy(() -> service.rattacher(action.getId(), cible.getId())).hasMessageContaining("gestion");
        when(perm.detient(GESTION)).thenReturn(true);
        assertThatThrownBy(() -> service.rattacher(action.getId(), cible.getId())).hasMessageContaining("pas en traitement");
        cible.setStatut(StatutEnjeu.EN_TRAITEMENT);
        enjeu.setConfidentiel(true);
        when(perm.detient("ENJ_CONFIDENTIAL")).thenReturn(true);
        assertThatThrownBy(() -> service.rattacher(action.getId(), cible.getId())).hasMessageContaining("confidentiel");
        enjeu.setConfidentiel(false);

        assertThat(service.rattacher(action.getId(), cible.getId())).satisfies(r -> {
            assertThat(r.numero()).isEqualTo("A-2026-002");
            assertThat(r.enjeuReference()).isEqualTo("ENJ-2026-009");
            assertThat(r.avancement()).isEqualTo(40);
        });

        assertThat(action.getStatut()).isEqualTo(StatutAction.ANNULEE);
        assertThat(action.getMotifAnnulation()).contains("ENJ-2026-009", "A-2026-002");
        verify(circuit).ouvrir(any(), eq(cible));
        verify(circuit).oublier(action.getId());
        verify(registre).informerLeCircuit(enjeu);
        verify(registre).informerLeCircuit(cible);
    }
}
