package com.qualiapproche.workflow.adapter;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.utils.PermissionsPortee;
import com.qualiapproche.workflow.core.model.ExecutionContext;
import com.qualiapproche.workflow.model.WorkflowValidationInstance;
import com.qualiapproche.workflow.persistence.model.IWorkflowData;
import com.qualiapproche.workflow.persistence.model.TransitionPersistante;
import com.qualiapproche.workflow.service.ReglagesOrganisation;
import com.qualiapproche.workflow.service.RolesUtilisateurService;
import com.qualiapproche.workflow.service.StructureUtilisateurService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PermissionRequiseCumulativeTest {

    private PermissionChecker permissions;
    private WorkflowConditionAdapter adapter;
    private ExecutionContext<IWorkflowData> contexte;
    private TransitionPersistante transition;

    @BeforeEach
    void setUp() {
        permissions = mock(PermissionChecker.class);
        adapter = new WorkflowConditionAdapter(mock(RolesUtilisateurService.class),
                mock(StructureUtilisateurService.class), permissions, mock(ReglagesOrganisation.class));
        Jwt jwt = Jwt.withTokenValue("jeton").header("alg", "none").subject("titulaire")
                .issuedAt(java.time.Instant.EPOCH).expiresAt(java.time.Instant.EPOCH.plusSeconds(60)).build();
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(jwt, null));
        contexte = new ExecutionContext<>();
        contexte.setData(WorkflowValidationInstance.builder().id(UUID.randomUUID())
                .resourceId(UUID.randomUUID().toString()).resourceType("RISQUE")
                .titulaireId("titulaire").build());
        transition = new TransitionPersistante("1", null, null);
        transition.setPermission("@TITULAIRE");
        transition.setRequiredPermission("RSK_ASSESS");
    }

    @AfterEach
    void nettoyer() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void titulaireSansPermissionEstRefuse() {
        assertThat(adapter.estAutorise(contexte, transition)).isFalse();
    }

    @Test
    void permissionSansEtreTitulaireEstRefusee() {
        when(permissions.detient("RSK_ASSESS")).thenReturn(true);
        Jwt jwt = Jwt.withTokenValue("jeton").header("alg", "none").subject("autre")
                .issuedAt(java.time.Instant.EPOCH).expiresAt(java.time.Instant.EPOCH.plusSeconds(60)).build();
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(jwt, null));

        assertThat(adapter.estAutorise(contexte, transition)).isFalse();
    }

    @Test
    void titulaireEtPermissionSontCumulatifs() {
        when(permissions.detient("RSK_ASSESS")).thenReturn(true);

        assertThat(adapter.estAutorise(contexte, transition)).isTrue();
    }

    @Test
    void privilegeGlobalNeRemplacePasLaPermissionMetier() {
        when(permissions.detient(PermissionsPortee.DECIDER_PARTOUT)).thenReturn(true);

        assertThat(adapter.estAutorise(contexte, transition)).isFalse();
    }
}
