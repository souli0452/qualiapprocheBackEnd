package com.qualiapproche.workflow.service;

import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.common.dto.DepotNotificationDto;
import com.qualiapproche.workflow.config.LienVersLeDossier;
import com.qualiapproche.workflow.config.PlanificateurRelancesWorkflow;
import com.qualiapproche.workflow.event.DestinatairesDeLEtape;
import com.qualiapproche.workflow.event.NotificateurEtapeParEmail;
import com.qualiapproche.workflow.model.ValidationStatus;
import com.qualiapproche.workflow.model.WorkflowStep;
import com.qualiapproche.workflow.model.WorkflowValidationInstance;
import com.qualiapproche.workflow.repository.WorkflowStepRepository;
import com.qualiapproche.workflow.repository.WorkflowValidationInstanceRepository;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@org.mockito.junit.jupiter.MockitoSettings(strictness = org.mockito.quality.Strictness.LENIENT)
class RelancesWorkflowServiceTest {

    @Mock private WorkflowValidationInstanceRepository instances;
    @Mock private WorkflowStepRepository etapes;
    @Mock private DestinatairesDeLEtape destinatairesDeLEtape;
    @Mock private DestinatairesEtapeService destinatairesEtapeService;
    @Mock private NotificationsUtilisateurService notifications;
    @Mock private NotificateurEtapeParEmail emails;
    @Mock private LienVersLeDossier liens;
    @Mock private ReglagesOrganisation reglages;

    private RelancesWorkflowService service;
    private WorkflowStep etape;
    private WorkflowValidationInstance instance;
    private DestinataireDto responsable;
    private DestinataireDto manager;

    @BeforeEach
    void setUp() {
        service = new RelancesWorkflowService(instances, etapes, destinatairesDeLEtape,
                destinatairesEtapeService, notifications, emails, liens, reglages);
        ReflectionTestUtils.setField(service, "avanceR1", 2);
        ReflectionTestUtils.setField(service, "decalageR2", 0);
        ReflectionTestUtils.setField(service, "decalageEscalade", 0);

        etape = WorkflowStep.builder().id(1L).code("VALIDATION").nomEtape("Validation")
                .delaiJours(2).responsableRole("@TITULAIRE").roleEscalade("RISK_MANAGER").build();
        instance = WorkflowValidationInstance.builder().id(UUID.randomUUID())
                .resourceId(UUID.randomUUID().toString()).resourceType("RISQUE")
                .workflowCode(UUID.randomUUID().toString()).referenceLisible("R-2026-001")
                .etatCode("1").status(ValidationStatus.EN_COURS)
                .etapeEntreeLe(LocalDateTime.of(2026, 1, 1, 8, 0))
                .titulaireId("titulaire").structureId("structure").build();
        responsable = DestinataireDto.builder().userId("titulaire").email("porteur@exemple.fr").build();
        manager = DestinataireDto.builder().userId("manager").email("manager@exemple.fr").build();

        when(etapes.findByDelaiJoursIsNotNull()).thenReturn(List.of(etape));
        when(instances.findByStatus(ValidationStatus.EN_COURS)).thenReturn(List.of(instance));
        when(destinatairesDeLEtape.resoudre(eq(etape), any())).thenReturn(List.of(responsable));
        when(destinatairesEtapeService.destinatairesDuRole("RISK_MANAGER", "structure"))
                .thenReturn(List.of(manager));
    }

    /** Entré le jeudi 1er janvier, avec un délai de dix jours ouvrés : l'échéance est le jeudi 15. */
    private void dixJoursOuvres() {
        etape.setDelaiJours(10);
        etape.setDelaiOuvre(true);
    }

    @Test
    void r1DeuxJoursAvantPuisR2EtEscaladeALEcheance() {
        dixJoursOuvres();
        service.executer(LocalDate.of(2026, 1, 12));
        verify(notifications, never()).deposer(any());

        service.executer(LocalDate.of(2026, 1, 13));
        assertThat(instance.getR1EnvoyeeLe()).isNotNull();
        service.executer(LocalDate.of(2026, 1, 14));
        assertThat(instance.getR2EnvoyeeLe()).isNull();

        service.executer(LocalDate.of(2026, 1, 15));
        assertThat(instance.getR2EnvoyeeLe()).isNotNull();
        assertThat(instance.getEscaladeEnvoyeeLe()).isNotNull();
        service.executer(LocalDate.of(2026, 1, 16));

        ArgumentCaptor<DepotNotificationDto> depots = ArgumentCaptor.forClass(DepotNotificationDto.class);
        verify(notifications, times(3)).deposer(depots.capture());
        assertThat(depots.getAllValues()).extracting(DepotNotificationDto::code)
                .containsExactly("R1", "R2", "R3");
        assertThat(depots.getAllValues()).extracting(DepotNotificationDto::destinataireId)
                .containsExactly("titulaire", "titulaire", "manager");
        assertThat(depots.getAllValues().get(0).message()).contains("avant le 15/01/2026");
        verify(emails).notifier(eq(etape), eq("R1"), any(), anyList());
        verify(emails).notifier(eq(etape), eq("R2"), any(), anyList());
        verify(emails).notifier(eq(etape), eq("R3"), any(), anyList());
    }

    @Test
    void dossierDejaEchuNeRecoitPasLeRappelDAvantEcheance() {
        service.executer(LocalDate.of(2026, 1, 20));

        assertThat(instance.getR1EnvoyeeLe()).isNull();
        assertThat(instance.getR2EnvoyeeLe()).isNotNull();
        assertThat(instance.getEscaladeEnvoyeeLe()).isNotNull();
        service.executer(LocalDate.of(2026, 1, 21));
        verify(notifications, times(2)).deposer(any());
    }

    @Test
    void sansRoleDEscaladeSeuleLaPersonneAttendueEstRelancee() {
        etape.setRoleEscalade(null);

        service.executer(LocalDate.of(2026, 1, 20));

        verify(notifications, times(1)).deposer(any());
        assertThat(instance.getEscaladeEnvoyeeLe()).isNull();
    }

    @Test
    void reglageDeLOrganisationLEmporteEtUneValeurIllisibleEstIgnoree() {
        dixJoursOuvres();
        when(reglages.valeur("WORKFLOW_RELANCE_R1_JOURS")).thenReturn("1");
        service.executer(LocalDate.of(2026, 1, 13));
        assertThat(instance.getR1EnvoyeeLe()).isNull();

        when(reglages.valeur("WORKFLOW_RELANCE_R1_JOURS")).thenReturn("un");
        service.executer(LocalDate.of(2026, 1, 13));
        assertThat(instance.getR1EnvoyeeLe()).isNotNull();
    }

    @Test
    void escaladePeutEtreDecaleeApresLaDeuxiemeRelance() {
        when(reglages.valeur("WORKFLOW_ESCALADE_JOURS")).thenReturn("2");
        service.executer(LocalDate.of(2026, 1, 3));
        assertThat(instance.getR2EnvoyeeLe()).isNotNull();
        assertThat(instance.getEscaladeEnvoyeeLe()).isNull();

        service.executer(LocalDate.of(2026, 1, 5));
        assertThat(instance.getEscaladeEnvoyeeLe()).isNotNull();
    }

    @Test
    void aucunDestinataireNeMarquePasLaRelanceCommeEmise() {
        when(destinatairesDeLEtape.resoudre(eq(etape), any())).thenReturn(List.of());

        service.executer(LocalDate.of(2026, 1, 3));

        assertThat(instance.getR1EnvoyeeLe()).isNull();
        verify(instances, never()).save(any());
        verify(notifications, never()).deposer(any());
    }

    @Test
    void tacheQuotidienneProtegeeParShedLock() throws Exception {
        SchedulerLock verrou = PlanificateurRelancesWorkflow.class
                .getMethod("relancerLesEtapesEnRetard").getAnnotation(SchedulerLock.class);

        assertThat(verrou).isNotNull();
        assertThat(verrou.name()).isEqualTo("workflow-relances-etapes");
    }
}
