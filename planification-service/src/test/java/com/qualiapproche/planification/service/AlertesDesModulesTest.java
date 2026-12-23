package com.qualiapproche.planification.service;

import com.qualiapproche.common.dto.maitrise.AuditDuProcessusDto;
import com.qualiapproche.common.dto.maitrise.DemandeDocumentDuProcessusDto;
import com.qualiapproche.common.dto.maitrise.NcDuProcessusDto;
import com.qualiapproche.common.dto.maitrise.PlanActionDuProcessusDto;
import com.qualiapproche.planification.client.AmeliorationClient;
import com.qualiapproche.planification.client.EvaluationClient;
import com.qualiapproche.planification.client.SupportClient;
import com.qualiapproche.planification.dto.Candidat;
import com.qualiapproche.planification.entities.TypeAlerte;
import com.qualiapproche.planification.enumeration.ObjetCible;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Les règles AL-04 à AL-08, lues dans les modules voisins (seuils repris du paramétrage livré). */
class AlertesDesModulesTest {

    private static final UUID PROCESSUS = UUID.randomUUID();
    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 11, 20);

    private final AmeliorationClient amelioration = mock(AmeliorationClient.class);
    private final EvaluationClient evaluation = mock(EvaluationClient.class);
    private final SupportClient support = mock(SupportClient.class);

    private static SourceDAlertes.Contexte contexte() {
        Map<String, TypeAlerte> regles = new HashMap<>();
        for (String[] r : new String[][]{{"AL-04", "15"}, {"AL-05", "0"}, {"AL-06", "0"}, {"AL-07", "15"}, {"AL-08", "30"}}) {
            regles.put(r[0], TypeAlerte.builder().code(r[0]).seuil(Integer.parseInt(r[1])).build());
        }
        return new SourceDAlertes.Contexte(PROCESSUS, UUID.randomUUID(), regles, AUJOURDHUI);
    }

    @Test
    @DisplayName("AL-04 : NC non close sans évolution depuis plus de 15 jours ; AL-05 : action échue non soldée")
    void nc_et_plans() {
        when(amelioration.nonConformites(PROCESSUS)).thenReturn(List.of(
                new NcDuProcessusDto(UUID.randomUUID(), "NC-1", null, null, null, null, null, "Imputation", null,
                        LocalDateTime.of(2026, 10, 1, 9, 0), false),
                new NcDuProcessusDto(UUID.randomUUID(), "NC-2", null, null, null, null, null, null, null,
                        LocalDateTime.of(2026, 11, 15, 9, 0), false),
                new NcDuProcessusDto(UUID.randomUUID(), "NC-3", null, null, null, null, null, null, null,
                        LocalDateTime.of(2026, 1, 1, 9, 0), true)));
        when(amelioration.plans(PROCESSUS)).thenReturn(List.of(
                new PlanActionDuProcessusDto(UUID.randomUUID(), null, "NC-1", "a", "Awa", AUJOURDHUI.minusDays(2), "NON_TRAITER", false),
                new PlanActionDuProcessusDto(UUID.randomUUID(), null, "NC-1", "b", null, AUJOURDHUI.minusDays(2), "TRAITER", true),
                new PlanActionDuProcessusDto(UUID.randomUUID(), null, "NC-1", "c", null, AUJOURDHUI, "NON_TRAITER", false)));

        List<Candidat> candidats = new AlertesDesNonConformites(amelioration).candidats(contexte());

        assertThat(candidats).extracting(Candidat::typeCode).containsExactly("AL-04", "AL-05");
        assertThat(candidats.get(0).message()).contains("NC-1").contains("Imputation").contains("50 jours");
        assertThat(candidats.get(1).objetType()).isEqualTo(ObjetCible.PLAN_ACTION);
    }

    @Test
    @DisplayName("AL-06 : audit en retard ; AL-07 : audit planifié dans les 15 jours")
    void audits() {
        when(evaluation.audits(PROCESSUS)).thenReturn(List.of(
                new AuditDuProcessusDto(UUID.randomUUID(), "AUD-1", null, AUJOURDHUI.minusDays(3), null, "EN_RETARD", true, 3L),
                new AuditDuProcessusDto(UUID.randomUUID(), "AUD-2", null, AUJOURDHUI.plusDays(10), null, "PLANIFIE", false, null),
                new AuditDuProcessusDto(UUID.randomUUID(), "AUD-3", null, AUJOURDHUI.plusDays(40), null, "PLANIFIE", false, null)));

        List<Candidat> candidats = new AlertesDesAudits(evaluation).candidats(contexte());

        assertThat(candidats).extracting(Candidat::typeCode).containsExactly("AL-06", "AL-07");
        assertThat(candidats.get(1).message()).contains("AUD-2").contains("10 jours");
    }

    @Test
    @DisplayName("AL-08 : demande documentaire en cours depuis plus de 30 jours")
    void demandes() {
        when(support.demandes(PROCESSUS)).thenReturn(List.of(
                new DemandeDocumentDuProcessusDto(UUID.randomUUID(), "MODIFICATION", "EN_COURS", "PRO-01", "t", null, null,
                        LocalDateTime.of(2026, 9, 1, 8, 0)),
                new DemandeDocumentDuProcessusDto(UUID.randomUUID(), "MODIFICATION", "EXECUTEE", "PRO-02", "t", null, null,
                        LocalDateTime.of(2026, 9, 1, 8, 0)),
                new DemandeDocumentDuProcessusDto(UUID.randomUUID(), "SUPPRESSION", "EN_COURS", "PRO-03", "t", null, null,
                        LocalDateTime.of(2026, 11, 1, 8, 0))));

        assertThat(new AlertesDesDemandesDocumentaires(support).candidats(contexte()))
                .singleElement().satisfies(c -> assertThat(c.message()).contains("PRO-01").contains("80 jours"));
    }
}
