package com.qualiapproche.amelioration.service;

import com.qualiapproche.amelioration.client.RisquesClient;
import com.qualiapproche.amelioration.client.UtilisateurClient;
import com.qualiapproche.amelioration.entities.PlanAction;
import com.qualiapproche.amelioration.entities.mappers.PlanActionMapper;
import com.qualiapproche.amelioration.messagerie.MessageSortant;
import com.qualiapproche.amelioration.repository.PlanActionRepository;
import com.qualiapproche.amelioration.service.impl.PieceJointeStockageService;
import com.qualiapproche.amelioration.service.impl.PlanActionServiceImpl;
import com.qualiapproche.amelioration.service.impl.PlansActionDeLaNonConformiteService;
import com.qualiapproche.amelioration.service.impl.PlansDUneSource;
import com.qualiapproche.amelioration.service.impl.SourcesDesPlans;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.dto.PlanActionDto;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.AvancementDesPlans;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.utils.OrigineDuPlan;
import com.qualiapproche.common.utils.StatutEnum;
import feign.FeignException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Les actions d'un risque (écart C4) : rattachées à leur source, proposées puis engagées au
 * traitement, et leur avancement publié au registre.
 */
class PlansDUnRisqueTest {

    private final UUID risqueId = UUID.randomUUID();
    private final UUID responsable = UUID.randomUUID();

    private final PlanActionRepository depot = mock(PlanActionRepository.class);
    private final PlanActionMapper mapper = mock(PlanActionMapper.class);
    private final RisquesClient risques = mock(RisquesClient.class);
    private final PermissionChecker permissions = mock(PermissionChecker.class);
    private final PlansActionDeLaNonConformiteService plansDesNc = mock(PlansActionDeLaNonConformiteService.class);
    @SuppressWarnings("unchecked")
    private final BoiteDEnvoi<MessageSortant> boite = mock(BoiteDEnvoi.class);

    private final SourcesDesPlans sources = new SourcesDesPlans(risques, permissions);
    private final PlansDUneSource plansDUneSource = new PlansDUneSource(depot, plansDesNc, boite);
    private final List<PlanAction> enregistres = new ArrayList<>();
    private PlanActionServiceImpl service;

    @BeforeEach
    void preparer() {
        service = new PlanActionServiceImpl(null, mapper, null, depot, null, null, null,
                mock(PieceJointeStockageService.class), plansDesNc, plansDUneSource, sources, null, null, permissions,
                null, mock(UtilisateurClient.class));
        when(permissions.detient("risque-treat")).thenReturn(true);
        when(mapper.toEntity(any(PlanActionDto.class))).thenAnswer(i -> {
            PlanActionDto dto = i.getArgument(0);
            PlanAction plan = new PlanAction();
            plan.setResponsableId(dto.getResponsableId() == null ? null : UUID.fromString(dto.getResponsableId()));
            plan.setResponsableNomComplet(dto.getResponsableNomComplet());
            plan.setCritereEfficacite(dto.getCritereEfficacite());
            plan.setTypeSource(dto.getTypeSource());
            plan.setSourceId(dto.getSourceId());
            plan.setSourceReference("falsifiée");
            return plan;
        });
        when(mapper.toDto(any(PlanAction.class))).thenReturn(new PlanActionDto());
        when(depot.save(any(PlanAction.class))).thenAnswer(i -> {
            PlanAction plan = i.getArgument(0);
            if (plan.getId() == null) {
                plan.setId(UUID.randomUUID());
                enregistres.add(plan);
            }
            return plan;
        });
        when(depot.findByTypeSourceAndSourceIdOrderByCreatedAtAsc(OrigineDuPlan.RISQUE, risqueId)).thenReturn(enregistres);
    }

    private void risque(String statut, String option) {
        when(risques.lire(risqueId)).thenReturn(new RisquesClient.RisqueLu(risqueId, "R-2026-004", "Rupture",
                "Achats", new RisquesClient.Valeur(statut, statut),
                option == null ? null : new RisquesClient.Valeur(option, option)));
    }

    private PlanActionDto action(boolean avecResponsable) {
        PlanActionDto dto = new PlanActionDto();
        dto.setTypeSource(OrigineDuPlan.RISQUE);
        dto.setSourceId(risqueId);
        dto.setCritereEfficacite("Aucune rupture sur 6 mois");
        dto.setResponsableNomComplet("Awa");
        if (avecResponsable) {
            dto.setResponsableId(responsable.toString());
        }
        return dto;
    }

    @Test
    @DisplayName("Proposée pendant l'analyse : rattachée au risque, numérotée, non engagée, relevé publié")
    void proposition() throws IOException {
        risque("EN_ANALYSE", "REDUIRE");

        service.createPlanActionDto(action(true));

        PlanAction plan = enregistres.get(0);
        assertThat(plan.getTypeSource()).isEqualTo(OrigineDuPlan.RISQUE);
        assertThat(plan.getSourceReference()).isEqualTo("R-2026-004");
        assertThat(plan.getProcEmetteur()).isEqualTo("Achats");
        assertThat(plan.getNonConformeId()).isNull();
        assertThat(plan.getNumeroOdre()).isEqualTo("1");
        assertThat(plan.getStatus()).isEqualTo(StatutEnum.INACTIF);
        verify(plansDesNc, never()).engager(any());
        verify(boite).deposer(eq(AdressesMessagerie.AVANCEMENT_DES_PLANS), eq(AdressesMessagerie.TYPE_AVANCEMENT_DES_PLANS),
                any(AvancementDesPlans.class));
    }

    @Test
    @DisplayName("Ajoutée pendant le traitement, avec un responsable : engagée aussitôt")
    void pendant_le_traitement() throws IOException {
        risque("EN_TRAITEMENT", "REDUIRE");

        service.createPlanActionDto(action(true));

        verify(plansDesNc).engager(enregistres.get(0));
    }

    @Test
    @DisplayName("Refusée sur un risque accepté, clos, illisible, ou sans critère d'efficacité")
    void refus() {
        risque("EN_ANALYSE", "ACCEPTER");
        assertThatThrownBy(() -> service.createPlanActionDto(action(true)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e -> ((ResponseStatusException) e).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        risque("CLOS", "REDUIRE");
        assertThatThrownBy(() -> service.createPlanActionDto(action(true)))
                .extracting(e -> ((ResponseStatusException) e).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        when(risques.lire(risqueId)).thenThrow(mock(FeignException.NotFound.class));
        assertThatThrownBy(() -> service.createPlanActionDto(action(true)))
                .extracting(e -> ((ResponseStatusException) e).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        PlanActionDto sansCritere = action(true);
        sansCritere.setCritereEfficacite(" ");
        assertThatThrownBy(() -> service.createPlanActionDto(sansCritere))
                .extracting(e -> ((ResponseStatusException) e).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(enregistres).isEmpty();
    }

    @Test
    @DisplayName("Sans la permission de traiter les risques, aucune action ne s'y rattache")
    void sans_permission() {
        risque("EN_TRAITEMENT", "REDUIRE");
        when(permissions.detient("risque-treat")).thenReturn(false);

        assertThatThrownBy(() -> service.createPlanActionDto(action(true)))
                .extracting(e -> ((ResponseStatusException) e).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("L'engagement reprend les seules propositions qui ont un responsable, et publie le relevé")
    void engagement() {
        PlanAction engage = plan(UUID.randomUUID(), StatutEnum.TRAITER);
        engage.setWorkflowId(UUID.randomUUID());
        PlanAction aEngager = plan(responsable, StatutEnum.INACTIF);
        PlanAction sansResponsable = plan(null, StatutEnum.INACTIF);
        enregistres.addAll(List.of(engage, aEngager, sansResponsable));

        int engages = plansDUneSource.engager(OrigineDuPlan.RISQUE, risqueId);

        assertThat(engages).isEqualTo(1);
        verify(plansDesNc).engager(aEngager);
        verify(plansDesNc, never()).engager(engage);
        verify(plansDesNc, never()).engager(sansResponsable);
        org.mockito.ArgumentCaptor<AvancementDesPlans> releve = org.mockito.ArgumentCaptor.forClass(AvancementDesPlans.class);
        verify(boite).deposer(eq(AdressesMessagerie.AVANCEMENT_DES_PLANS), any(), releve.capture());
        assertThat(releve.getValue().getTotal()).isEqualTo(3);
        assertThat(releve.getValue().getSoldes()).isEqualTo(1);
    }

    private PlanAction plan(UUID responsableId, StatutEnum statut) {
        PlanAction plan = new PlanAction();
        plan.setId(UUID.randomUUID());
        plan.setTypeSource(OrigineDuPlan.RISQUE);
        plan.setSourceId(risqueId);
        plan.setResponsableId(responsableId);
        plan.setStatus(statut);
        return plan;
    }
}
