package com.qualiapproche.workflow.controller;

import com.qualiapproche.common.config.PermissionConfig;
import com.qualiapproche.workflow.core.port.input.IWorkflowEnginePort;
import com.qualiapproche.workflow.dto.WorkflowDto;
import com.qualiapproche.workflow.model.Workflow;
import com.qualiapproche.workflow.persistence.model.IWorkflowData;
import com.qualiapproche.workflow.persistence.model.TransitionPersistante;
import com.qualiapproche.workflow.persistence.model.WorkflowPersistant;
import com.qualiapproche.workflow.repository.ValidationHistoryRepository;
import com.qualiapproche.workflow.repository.WorkflowFieldValueRepository;
import com.qualiapproche.workflow.repository.WorkflowRepository;
import com.qualiapproche.workflow.repository.WorkflowStepFieldRepository;
import com.qualiapproche.workflow.repository.WorkflowStepRepository;
import com.qualiapproche.workflow.repository.WorkflowTransitionRepository;
import com.qualiapproche.workflow.repository.WorkflowValidationInstanceRepository;
import com.qualiapproche.workflow.service.WorkflowService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import org.junit.jupiter.api.function.Executable;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.qualiapproche.common.annotation.RequirePermissions;

/**
 * Protection de l'administration des circuits.
 *
 * <p>Jusqu'ici aucune de ces trois opérations n'était protégée : tout utilisateur authentifié
 * pouvait réécrire ou supprimer le circuit de validation de l'organisation. Ce test vérifie à la
 * fois la règle métier (seul {@code workflow-write} passe) et son câblage — le bean {@code perm}
 * doit être présent dans ce service, et {@code @RequirePermissions} doit rester lisible à travers
 * le proxy posé par la sécurité de méthode.</p>
 *
 * <p>Le service est réel, ses seuls dépôts étant mockés : le JDK de compilation est plus récent
 * que le Byte Buddy embarqué, qui ne sait donc pas mocker de classe. Le test y gagne — c'est bien
 * le chemin contrôleur → service qui est exercé.</p>
 */
@SpringJUnitConfig(WorkflowControllerAutorisationTest.ConfigurationDeTest.class)
class WorkflowControllerAutorisationTest {

    @Configuration
    @EnableMethodSecurity
    @Import(PermissionConfig.class)
    static class ConfigurationDeTest {

        @Bean WorkflowRepository workflowRepository() { return Mockito.mock(WorkflowRepository.class); }
        @Bean WorkflowValidationInstanceRepository validationInstanceRepository() { return Mockito.mock(WorkflowValidationInstanceRepository.class); }
        @Bean ValidationHistoryRepository historyRepository() { return Mockito.mock(ValidationHistoryRepository.class); }
        @Bean WorkflowStepFieldRepository stepFieldRepository() { return Mockito.mock(WorkflowStepFieldRepository.class); }
        @Bean WorkflowFieldValueRepository fieldValueRepository() { return Mockito.mock(WorkflowFieldValueRepository.class); }
        @Bean WorkflowTransitionRepository transitionRepository() { return Mockito.mock(WorkflowTransitionRepository.class); }
        @Bean WorkflowStepRepository stepRepository() { return Mockito.mock(WorkflowStepRepository.class); }
        @Bean ApplicationEventPublisher eventPublisher() { return Mockito.mock(ApplicationEventPublisher.class); }

        @Bean
        @SuppressWarnings("unchecked")
        IWorkflowEnginePort<IWorkflowData, TransitionPersistante, WorkflowPersistant> moteur() {
            return Mockito.mock(IWorkflowEnginePort.class);
        }

        @Bean
        WorkflowService workflowService(
                IWorkflowEnginePort<IWorkflowData, TransitionPersistante, WorkflowPersistant> pMoteur,
                ValidationHistoryRepository pHistory, ApplicationEventPublisher pPublisher,
                WorkflowRepository pWorkflows, WorkflowValidationInstanceRepository pInstances,
                WorkflowStepFieldRepository pStepFields, WorkflowFieldValueRepository pFieldValues,
                WorkflowTransitionRepository pTransitions, WorkflowStepRepository pSteps) {
            // Pas de proxy ici : ce contexte de test ne monte pas la gestion transactionnelle.
            // Voir WorkflowService#self().
            return new WorkflowService(pMoteur, pHistory, pPublisher, pWorkflows, pInstances,
                    pStepFields, pFieldValues, pTransitions, pSteps,
                    org.mockito.Mockito.mock(com.qualiapproche.workflow.service.StructureUtilisateurService.class),
                    null);
        }

        @Bean
        WorkflowController workflowController(WorkflowService pService,
                                              com.qualiapproche.common.config.PermissionChecker pPerm) {
            return new WorkflowController(pService,
                    org.mockito.Mockito.mock(
                            com.qualiapproche.workflow.service.NotificationsUtilisateurService.class), pPerm);
        }
    }

    @Autowired private WorkflowController controller;
    @Autowired private WorkflowRepository workflowRepository;
    @Autowired private WorkflowValidationInstanceRepository validationInstanceRepository;

    private final UUID workflowId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        Mockito.reset(workflowRepository, validationInstanceRepository);
        Workflow aCircuit = Workflow.builder().nom("Validation standard").resourceType("DOCUMENT").actif(true).build();
        aCircuit.setId(workflowId);
        when(workflowRepository.findById(workflowId)).thenReturn(Optional.of(aCircuit));
        when(validationInstanceRepository.existsByEtatCodeInAndStatus(anyList(), any())).thenReturn(false);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        org.springframework.web.context.request.RequestContextHolder.resetRequestAttributes();
    }

    /** Simule une requête relayée par la passerelle : elle y gagne ses en-têtes X-Forwarded-*. */
    private void viaLaPasserelle() {
        org.springframework.mock.web.MockHttpServletRequest aRequete =
                new org.springframework.mock.web.MockHttpServletRequest();
        aRequete.addHeader("X-Forwarded-For", "203.0.113.7");
        org.springframework.web.context.request.RequestContextHolder.setRequestAttributes(
                new org.springframework.web.context.request.ServletRequestAttributes(aRequete));
    }

    private void authentifierAvec(String... permissions) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("agent-qualite", "n/a",
                        Arrays.stream(permissions).map(SimpleGrantedAuthority::new).toList()));
    }

    /** Vérifie que la sécurité laisse passer : l'issue métier de l'appel n'est pas le sujet. */
    private void assertNonBloqueParLaSecurite(Executable pAppel) {
        try {
            pAppel.execute();
        } catch (AccessDeniedException e) {
            throw new AssertionError("L'appel a été refusé par la sécurité alors qu'il devait passer.", e);
        } catch (Throwable ignored) {
            // Échec métier (dépôt mocké, dossier absent…) : hors sujet ici.
        }
    }

    // ------------------------------------------------------------------ refus

    @Test
    @DisplayName("Un utilisateur authentifié sans permission ne peut pas créer de circuit")
    void creation_sansPermission_refusee() {
        authentifierAvec("workflow-read");

        assertThatThrownBy(() -> controller.createWorkflow(new WorkflowDto()))
                .isInstanceOf(AccessDeniedException.class);
        verify(workflowRepository, never()).save(any());
    }

    @Test
    @DisplayName("Un utilisateur authentifié sans permission ne peut pas modifier de circuit")
    void modification_sansPermission_refusee() {
        authentifierAvec("workflow-read");

        assertThatThrownBy(() -> controller.updateWorkflow(workflowId, new WorkflowDto()))
                .isInstanceOf(AccessDeniedException.class);
        verify(workflowRepository, never()).save(any());
    }

    @Test
    @DisplayName("Un utilisateur authentifié sans permission ne peut pas supprimer de circuit")
    void suppression_sansPermission_refusee() {
        authentifierAvec("workflow-read");

        assertThatThrownBy(() -> controller.deleteWorkflow(workflowId))
                .isInstanceOf(AccessDeniedException.class);
        verify(workflowRepository, never()).delete(any(Workflow.class));
    }

    @Test
    @DisplayName("Un appelant anonyme ne peut pas supprimer de circuit")
    void suppression_anonyme_refusee() {
        SecurityContextHolder.getContext().setAuthentication(
                new AnonymousAuthenticationToken("cle", "anonyme",
                        List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));

        assertThatThrownBy(() -> controller.deleteWorkflow(workflowId))
                .isInstanceOf(AccessDeniedException.class);
        verify(workflowRepository, never()).delete(any(Workflow.class));
    }

    // ------------------------------------------------------------------ autorisation

    @Test
    @DisplayName("La permission workflow-write autorise la suppression")
    void suppression_avecWorkflowWrite_autorisee() {
        authentifierAvec("workflow-write");

        controller.deleteWorkflow(workflowId);

        verify(workflowRepository).delete(any(Workflow.class));
    }

    @Test
    @DisplayName("La permission workflow-write autorise la création")
    void creation_avecWorkflowWrite_autorisee() {
        authentifierAvec("workflow-write");

        controller.createWorkflow(WorkflowDto.builder().nom("Validation standard")
                .resourceType("DOCUMENT").build());

        verify(workflowRepository).save(any());
    }

    @Test
    @DisplayName("La permission est reconnue quelle que soit sa casse")
    void administration_permissionEnMajuscules_autorisee() {
        authentifierAvec("WORKFLOW-WRITE");

        controller.deleteWorkflow(workflowId);

        verify(workflowRepository).delete(any(Workflow.class));
    }

    // ------------------------------------------------------------------ non-régression inter-services

    @Test
    @DisplayName("Les décisions restent ouvertes à la sécurité de méthode : leur habilitation est "
            + "portée par les transitions")
    void decisions_nonSoumisesAuxPermissions() {
        authentifierAvec("aucune-permission-utile");

        assertNonBloqueParLaSecurite(() -> controller.getAllWorkflows(PageRequest.of(0, 10)));
        assertNonBloqueParLaSecurite(() -> controller.validateStep(UUID.randomUUID(), null));
        assertNonBloqueParLaSecurite(() -> controller.rejectStep(UUID.randomUUID(), null));
    }

    // ------------------------------------------------------------------ lecture des instances

    @Test
    @DisplayName("Un compte sans aucun droit métier ne lit ni l'instance, ni l'état, ni les saisies d'un dossier")
    void lectureDesInstances_sansDroitMetier_refusee() {
        authentifierAvec("aucune-permission-utile");
        UUID aDossier = UUID.randomUUID();

        assertThatThrownBy(() -> controller.getLastValidationInstance(aDossier))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.getWorkflowState(aDossier))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.getWorkflowStates(List.of(aDossier)))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.avancementDesRessources(List.of(aDossier)))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.getValidationHistory(aDossier))
                .isInstanceOf(AccessDeniedException.class);
        verify(validationInstanceRepository, never())
                .findTopByResourceIdOrderByStartedAtDesc(any());
    }

    @Test
    @DisplayName("Les rôles métier qui ouvrent ces écrans les lisent toujours, copilote compris (sans workflow-read)")
    void lectureDesInstances_rolesMetier_autorisee() {
        // AGENT, PILOTE, RESPONSABLE_QUALITE : workflow-read ; COPILOTE : nc-read seulement ;
        // un rôle composé pour le seul pilotage : pilotage-read.
        for (String aPermission : List.of("workflow-read", "nc-read", "document-read", "pilotage-read")) {
            authentifierAvec(aPermission);
            UUID aDossier = UUID.randomUUID();

            assertNonBloqueParLaSecurite(() -> controller.getLastValidationInstance(aDossier));
            assertNonBloqueParLaSecurite(() -> controller.getWorkflowState(aDossier));
            assertNonBloqueParLaSecurite(() -> controller.getWorkflowStates(List.of(aDossier)));
            assertNonBloqueParLaSecurite(() -> controller.avancementDesRessources(List.of(aDossier)));
        }
    }

    @Test
    @DisplayName("Un service lit l'état des dossiers sans permission applicative")
    void lectureDesInstances_appelDeService_autorisee() {
        authentifierAvec("SERVICE_TECHNIQUE");

        assertNonBloqueParLaSecurite(() -> controller.getWorkflowState(UUID.randomUUID()));
        assertNonBloqueParLaSecurite(() -> controller.getWorkflowStates(List.of(UUID.randomUUID())));
        assertNonBloqueParLaSecurite(() -> controller.avancementDesRessources(List.of(UUID.randomUUID())));
    }

    // ------------------------------------------------------------------ ouverture d'un circuit

    @Test
    @DisplayName("Un compte sans aucun droit métier n'ouvre pas de circuit")
    void ouverture_sansDroitMetier_refusee() {
        authentifierAvec("aucune-permission-utile");

        assertThatThrownBy(() -> controller.initiateWorkflow(UUID.randomUUID(), "DOCUMENT", workflowId,
                "moi", null, "ma-structure", null))
                .isInstanceOf(AccessDeniedException.class);
        verify(validationInstanceRepository, never()).save(any());
    }

    @Test
    @DisplayName("Depuis le navigateur, un utilisateur ne s'ouvre pas de circuit en s'en faisant titulaire")
    void ouverture_parLaPasserelle_refuseeAUnUtilisateur() {
        authentifierAvec("workflow-read", "workflow-write", "nc-write");
        viaLaPasserelle();

        assertThatThrownBy(() -> controller.initiateWorkflow(UUID.randomUUID(), "DOCUMENT", workflowId,
                "agent-qualite", null, "sa-structure", null))
                .isInstanceOf(com.qualiapproche.common.exception.BusinessException.class)
                .hasMessageContaining("module du dossier");
        verify(validationInstanceRepository, never()).save(any());
        verify(workflowRepository, never()).findById(any());
    }

    @Test
    @DisplayName("Un module ouvre le circuit dans la requête de l'utilisateur, sous son jeton relayé")
    void ouverture_parUnModule_sousLeJetonDeLUtilisateur_autorisee() {
        // Appel Feign : pas de X-Forwarded-*, permissions relayées — ici celles d'un copilote.
        authentifierAvec("nc-read");

        assertNonBloqueParLaSecurite(() -> controller.initiateWorkflow(UUID.randomUUID(), "DOCUMENT",
                workflowId, "pilote-nomme", null, "structure-du-processus", null));
        verify(workflowRepository).findById(workflowId);
    }

    @Test
    @DisplayName("Un compte de service ouvre un circuit, même relayé par la passerelle")
    void ouverture_appelDeService_autorisee() {
        authentifierAvec("SERVICE_TECHNIQUE");
        viaLaPasserelle();

        assertNonBloqueParLaSecurite(() -> controller.initiateWorkflow(UUID.randomUUID(), "DOCUMENT",
                workflowId, "pilote-nomme", null, "structure-du-processus", null));
        verify(workflowRepository).findById(workflowId);
    }

    @Test
    @DisplayName("Un utilisateur n'ouvre pas de circuit au nom d'un autre")
    void ouverture_auNomDUnAutre_refuseeAUnUtilisateur() {
        authentifierAvec("workflow-write", "audit-conduct");

        assertThatThrownBy(() -> controller.initiateWorkflow(UUID.randomUUID(), "DOCUMENT", workflowId, null, null,
                null, "un-autre"))
                .isInstanceOf(com.qualiapproche.common.exception.BusinessException.class)
                .hasMessageContaining("Seul un service");
    }

    @Test
    @DisplayName("Un utilisateur ne soumet pas un dossier au nom de son créateur")
    void soumission_pourLeCreateur_refuseeAUnUtilisateur() {
        authentifierAvec("workflow-write", "circuit-decider-partout");

        assertThatThrownBy(() -> controller.soumettrePourLeCreateur(UUID.randomUUID(), "un-autre", null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Le contrôleur porte bien la déclaration de permissions, y compris une fois proxyfié")
    void declarationDePermissions_lisibleAtraversLeProxy() {
        var aAnnotation = controller.getClass()
                .getAnnotation(RequirePermissions.class);

        assertThat(aAnnotation)
                .as("sans cette annotation, PermissionChecker refuse tout en silence")
                .isNotNull();
        assertThat(aAnnotation.create()).containsExactly("workflow-write");
        assertThat(aAnnotation.update()).containsExactly("workflow-write");
        assertThat(aAnnotation.delete()).containsExactly("workflow-write");
    }
}
