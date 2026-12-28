package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.evaluation.client.PilotageClient;
import com.qualiapproche.evaluation.dto.ProcessusPiloteDto;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.Auditeur;
import com.qualiapproche.evaluation.entities.RapportGlobal;
import com.qualiapproche.evaluation.enumeration.StatutAudit;
import com.qualiapproche.evaluation.enumeration.StatutRapportGlobal;
import com.qualiapproche.evaluation.repository.SignatureRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Un pilote ne voit que les audits de ses processus, et leur rapport qu'à sa diffusion (points 6 et 11). */
class VisibiliteDesAuditsTest {

    private final PermissionChecker permissions = mock(PermissionChecker.class);
    private final PilotageClient pilotage = mock(PilotageClient.class);
    private final VisibiliteDesAudits visibilite = new VisibiliteDesAudits(permissions, pilotage, mock(SignatureRepository.class));
    private final UUID achats = UUID.randomUUID();
    private final UUID paie = UUID.randomUUID();

    @BeforeEach
    void preparer() {
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(
                Jwt.withTokenValue("jeton").header("alg", "none").subject("paul").build()));
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    private static Audit audit(UUID processus) {
        Audit a = Audit.builder().reference("AUD").statut(StatutAudit.EN_COURS).processusId(processus).build();
        a.setId(UUID.randomUUID());
        return a;
    }

    @Test
    @DisplayName("Le pilote de plusieurs processus voit les audits de chacun, pas ceux qu'il ne fait que consulter")
    void sesProcessus() {
        UUID stock = UUID.randomUUID();
        when(pilotage.mesProcessus()).thenReturn(List.of(new ProcessusPiloteDto(achats, "PILOTE"),
                new ProcessusPiloteDto(stock, "PILOTE"), new ProcessusPiloteDto(paie, "CONSULTATION")));
        assertThat(visibilite.voit(audit(achats))).isTrue();
        assertThat(visibilite.voit(audit(stock))).isTrue();
        assertThat(visibilite.voit(audit(paie))).isFalse();
    }

    @Test
    @DisplayName("Un auditeur de l'équipe voit son audit, et son rapport avant diffusion, sans piloter le processus")
    void membreDeLEquipe() {
        Audit a = audit(paie);
        a.getMembresEquipe().add(Auditeur.builder().utilisateurId("paul").build());
        assertThat(visibilite.voit(a)).isTrue();
        assertThat(visibilite.voitLeRapport(a)).isTrue();
    }

    @Test
    @DisplayName("Qui planifie, conduit ou valide les audits les voit tous")
    void fonctionsTransverses() {
        when(permissions.detient(any(String[].class))).thenReturn(true);
        assertThat(visibilite.voit(audit(paie))).isTrue();
    }

    @Test
    @DisplayName("Pilotage muet : rien ne s'ouvre")
    void panne() {
        when(pilotage.mesProcessus()).thenThrow(new IllegalStateException("injoignable"));
        assertThat(visibilite.voit(audit(achats))).isFalse();
    }

    @Test
    @DisplayName("Le rapport s'ouvre au pilote à sa diffusion, pas à sa vérification")
    void rapport() {
        Audit a = audit(achats);
        RapportGlobal r = RapportGlobal.builder().statut(StatutRapportGlobal.EN_VALIDATION).build();
        a.setRapportGlobal(r);
        assertThat(visibilite.voitLeRapport(a)).isFalse();
        r.setStatut(StatutRapportGlobal.DIFFUSE);
        assertThat(visibilite.voitLeRapport(a)).isTrue();
    }
}
