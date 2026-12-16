package com.qualiapproche.planification.pilotage.maitrise;

import com.qualiapproche.common.dto.maitrise.AuditDuProcessusDto;
import com.qualiapproche.common.dto.maitrise.NcDuProcessusDto;
import com.qualiapproche.common.dto.maitrise.PlanActionDuProcessusDto;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.planification.pilotage.processus.ProcessusService;
import com.qualiapproche.planification.risque.CriticiteDto;
import com.qualiapproche.planification.risque.PermissionsRisques;
import com.qualiapproche.planification.risque.RisqueResumeDto;
import com.qualiapproche.planification.risque.RisqueService;
import com.qualiapproche.planification.risque.StatutRisque;
import com.qualiapproche.planification.risque.ValeurDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** La zone « Actions et maîtrise » (UC-06) : un module en panne n'emporte pas les autres onglets. */
class MaitriseDuProcessusServiceTest {

    private static final UUID PROCESSUS = UUID.randomUUID();

    private final ProcessusService processus = mock(ProcessusService.class);
    private final AmeliorationClient amelioration = mock(AmeliorationClient.class);
    private final EvaluationClient evaluation = mock(EvaluationClient.class);
    private final SupportClient support = mock(SupportClient.class);
    private final RisqueService risques = mock(RisqueService.class);
    private final PermissionChecker perm = mock(PermissionChecker.class);
    private final MaitriseDuProcessusService service =
            new MaitriseDuProcessusService(processus, amelioration, evaluation, support, risques, perm);

    private static RisqueResumeDto risque(StatutRisque statut) {
        return new RisqueResumeDto(UUID.randomUUID(), "R-2026-001", "Risque", PROCESSUS, "Processus",
                ValeurDto.de(statut), null, (CriticiteDto) null, null, false);
    }

    private static NcDuProcessusDto nc(boolean close) {
        return new NcDuProcessusDto(UUID.randomUUID(), "NFQT-GSI-2026-00001", "r", null, null, null, null, null, null, null, close);
    }

    @Test
    @DisplayName("Chaque onglet compte ce qui est en cours ; un module injoignable rend son seul onglet indisponible")
    void onglets() {
        when(amelioration.nonConformites(PROCESSUS)).thenReturn(List.of(nc(false), nc(true)));
        when(amelioration.plans(PROCESSUS)).thenReturn(List.of(
                new PlanActionDuProcessusDto(UUID.randomUUID(), null, "N1", "a", null, null, "TRAITER", true)));
        when(evaluation.audits(PROCESSUS)).thenThrow(new IllegalStateException("503"));
        when(support.demandes(PROCESSUS)).thenReturn(List.of());

        MaitriseDto maitrise = service.lire(PROCESSUS);

        verify(processus).exigerAcces(PROCESSUS);
        assertThat(maitrise.nonConformites().enCours()).isEqualTo(1);
        assertThat(maitrise.nonConformites().elements()).hasSize(2);
        assertThat(maitrise.plansAction().enCours()).isZero();
        assertThat(maitrise.audits().disponible()).isFalse();
        assertThat(maitrise.audits().message()).isEqualTo("Données momentanément indisponibles");
        assertThat(maitrise.documents().disponible()).isTrue();
        assertThat(maitrise.risquesEtOpportunites().disponible()).isFalse();
        assertThat(maitrise.risquesEtOpportunites().message()).isEqualTo(MaitriseDuProcessusService.REGISTRE_FERME);
    }

    @Test
    @DisplayName("L'onglet Risques liste les risques du processus et compte ceux qui ne sont ni clos ni rejetés")
    void risques_du_processus() {
        when(perm.detient(PermissionsRisques.LECTURE, PermissionsRisques.GESTION)).thenReturn(true);
        when(risques.registre(PROCESSUS, null, false)).thenReturn(List.of(
                risque(StatutRisque.EN_ANALYSE), risque(StatutRisque.SOUS_SURVEILLANCE), risque(StatutRisque.CLOS)));

        MaitriseDto maitrise = service.lire(PROCESSUS);

        assertThat(maitrise.risquesEtOpportunites().disponible()).isTrue();
        assertThat(maitrise.risquesEtOpportunites().elements()).hasSize(3);
        assertThat(maitrise.risquesEtOpportunites().enCours()).isEqualTo(2);
    }

    @Test
    @DisplayName("Un audit clos ou annulé n'est plus en cours")
    void audit_en_cours() {
        assertThat(MaitriseDuProcessusService.auditEnCours(new AuditDuProcessusDto(null, null, null, null, null, "CLOTURE", false, null)))
                .isFalse();
        assertThat(MaitriseDuProcessusService.auditEnCours(new AuditDuProcessusDto(null, null, null, null, null, "PLANIFIE", false, null)))
                .isTrue();
    }
}
