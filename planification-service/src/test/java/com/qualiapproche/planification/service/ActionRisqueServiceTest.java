package com.qualiapproche.planification.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.planification.Connexion;
import com.qualiapproche.planification.dto.ActionDuRegistreDto;
import com.qualiapproche.planification.dto.ActionDuRegistreSaisie;
import com.qualiapproche.planification.entities.ActionRisque;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.OptionTraitement;
import com.qualiapproche.planification.enumeration.StatutRisque;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.numerotation.NumerotationDesActions;
import com.qualiapproche.planification.repository.ActionOpportuniteRepository;
import com.qualiapproche.planification.repository.ActionRisqueRepository;
import com.qualiapproche.planification.repository.RisqueRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les actions tenues par le registre : règles communes aux risques et aux opportunités, vues depuis un risque. */
class ActionRisqueServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID PROCESSUS = UUID.randomUUID();
    private static final UUID AGENT = UUID.randomUUID();

    private final ActionRisqueRepository actions = mock(ActionRisqueRepository.class);
    private final RisqueRepository depot = mock(RisqueRepository.class);
    private final RisqueService risques = mock(RisqueService.class);
    private final CircuitDesActions circuit = mock(CircuitDesActions.class);
    private final NumerotationDesActions numerotation = mock(NumerotationDesActions.class);
    private final PersonnesDeLaDirection personnes = mock(PersonnesDeLaDirection.class);
    private final PermissionChecker perm = mock(PermissionChecker.class);
    private final PiecesDesActions pieces = mock(PiecesDesActions.class);
    private final EngagementDesActions engagement =
            new EngagementDesActions(actions, mock(ActionOpportuniteRepository.class), numerotation, circuit);
    private final ActionRisqueService service = new ActionRisqueService(actions, new OutilsDesActions(engagement, circuit, pieces,
            personnes, mock(ProcessusService.class), perm, mock(Journal.class)), depot, risques);

    private final List<ActionRisque> enBase = new ArrayList<>();
    private Risque risque;

    @BeforeEach
    void preparer() {
        Connexion.en(DIRECTION, PROCESSUS);
        risque = Risque.builder().reference("R-2026-001").intitule("Rupture d'approvisionnement").processusId(PROCESSUS)
                .processusLibelle("Achats").statut(StatutRisque.EN_ANALYSE).responsableId("resp-1")
                .optionTraitement(OptionTraitement.REDUIRE).build();
        risque.setId(UUID.randomUUID());
        risque.setDirectionId(DIRECTION);
        when(risques.deLaDirection(risque.getId())).thenReturn(risque);
        when(depot.verrouiller(risque.getId())).thenReturn(Optional.of(risque));
        when(perm.detient("RSK_TREAT", "RSK_MANAGE")).thenReturn(true);
        when(personnes.exiger(any(), eq(DIRECTION))).thenReturn(new PersonnesDeLaDirection.Personne(AGENT.toString(), "Issa Koné", null));
        when(numerotation.action(eq(TypeElementRO.RISQUE), eq(DIRECTION), org.mockito.ArgumentMatchers.anyInt())).thenReturn("AR-2026-001");
        when(actions.findAllByRisqueIdOrderByCreatedAtAsc(risque.getId())).thenReturn(enBase);
        when(actions.save(any())).thenAnswer(i -> i.getArgument(0));
        when(actions.saveAndFlush(any())).thenAnswer(i -> {
            ActionRisque a = i.getArgument(0);
            if (a.getId() == null) {
                a.setId(UUID.randomUUID());
                enBase.add(a);
                when(actions.findById(a.getId())).thenReturn(Optional.of(a));
            }
            return a;
        });
    }

    @AfterEach
    void fermer() {
        Connexion.fermer();
    }

    private static ActionDuRegistreSaisie saisie(UUID responsable, String critere) {
        return new ActionDuRegistreSaisie("Qualifier un second fournisseur", null, null, responsable,
                LocalDate.now().plusMonths(3), critere);
    }

    @Test
    @DisplayName("Proposée pendant l'analyse, l'action attend la validation du traitement, qui l'engage une seule fois")
    void proposition_puis_engagement() {
        ActionDuRegistreDto proposee = service.ajouter(risque.getId(), saisie(AGENT, "Deux sources actives"));
        assertThat(proposee.statut().code()).isEqualTo("BROUILLON");
        assertThat(proposee.processusLibelle()).isEqualTo("Achats");
        verify(risques).surAvancementDesPlans(risque.getId(), 1, 0);
        verify(circuit, never()).ouvrir(any(), any());

        risque.setStatut(StatutRisque.EN_TRAITEMENT);
        engagement.duRisque(risque);
        engagement.duRisque(risque);

        verify(circuit, times(1)).ouvrir(any(), any());
        assertThat(enBase.get(0).getNumero()).isEqualTo("AR-2026-001");
        assertThat(enBase.get(0).getStatut()).isEqualTo(StatutAction.A_REALISER);
    }

    @Test
    @DisplayName("Pendant le traitement, une action part dès qu'elle a un responsable")
    void ajout_en_traitement() {
        risque.setStatut(StatutRisque.EN_TRAITEMENT);
        ActionDuRegistreDto sansResponsable = service.ajouter(risque.getId(), saisie(null, "Deux sources actives"));
        assertThat(sansResponsable.statut().code()).isEqualTo("BROUILLON");

        assertThat(service.modifier(sansResponsable.id(), saisie(AGENT, "Deux sources actives")).statut().code()).isEqualTo("A_REALISER");
        assertThatThrownBy(() -> service.modifier(sansResponsable.id(), saisie(AGENT, "Autre"))).hasMessageContaining("est engagée");
    }

    @Test
    @DisplayName("Refusée sans critère, sans droit, sur un risque accepté, clos ou archivé")
    void refus() {
        assertThatThrownBy(() -> service.ajouter(risque.getId(), saisie(AGENT, " "))).hasMessageContaining("critère d'efficacité");
        risque.setOptionTraitement(OptionTraitement.ACCEPTER);
        assertThatThrownBy(() -> service.ajouter(risque.getId(), saisie(AGENT, "C"))).hasMessageContaining("accepté");
        risque.setOptionTraitement(OptionTraitement.REDUIRE);
        risque.setStatut(StatutRisque.CLOS);
        assertThatThrownBy(() -> service.ajouter(risque.getId(), saisie(AGENT, "C"))).hasMessageContaining("à ce stade");
        risque.setStatut(StatutRisque.EN_ANALYSE);
        when(perm.detient("RSK_TREAT", "RSK_MANAGE")).thenReturn(false);
        assertThatThrownBy(() -> service.ajouter(risque.getId(), saisie(AGENT, "C"))).hasMessageContaining("RSK_TREAT");
        assertThat(enBase).isEmpty();
    }

    @Test
    @DisplayName("Soldée dans son circuit, l'action compte comme telle ; annulée, elle ne compte plus")
    void solde_et_annulation() {
        risque.setStatut(StatutRisque.EN_TRAITEMENT);
        UUID premiere = service.ajouter(risque.getId(), saisie(AGENT, "A")).id();
        UUID seconde = service.ajouter(risque.getId(), saisie(AGENT, "B")).id();

        service.surDecision(premiere, "REALISATION_A_VERIFIER", "DECLARER_L_ACTION_REALISEE", null, Map.of());
        service.surDecision(premiere, "EFFICACITE_A_MESURER", "CONFIRMER_LA_REALISATION", null, Map.of());
        service.surDecision(premiere, "EFFICACITE_A_MESURER", "SOLDER_L_ACTION", null, Map.of("constatEfficacite", "Atteint"));
        verify(risques).surAvancementDesPlans(risque.getId(), 2, 1);
        assertThat(enBase.get(0).getConstatEfficacite()).isEqualTo("Atteint");

        assertThatThrownBy(() -> service.annuler(seconde, null)).hasMessageContaining("motif");
        service.annuler(seconde, "Sans objet");
        verify(risques).surAvancementDesPlans(risque.getId(), 1, 1);
        verify(circuit).oublier(seconde);
        verify(depot, times(5)).verrouiller(risque.getId());
    }

    @Test
    @DisplayName("L'action d'une autre direction n'existe pas pour l'appelant")
    void autre_direction() {
        UUID id = service.ajouter(risque.getId(), saisie(AGENT, "A")).id();
        enBase.get(0).setDirectionId(UUID.randomUUID());
        assertThatThrownBy(() -> service.supprimer(id)).hasMessageContaining("Aucune action");
        assertThatThrownBy(() -> service.piece(id, UUID.randomUUID())).hasMessageContaining("Aucune action");
    }
}
