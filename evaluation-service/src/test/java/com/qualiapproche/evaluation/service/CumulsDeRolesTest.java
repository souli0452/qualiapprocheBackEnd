package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.evaluation.dto.SignatureDto;
import com.qualiapproche.evaluation.entities.ActivitePlan;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.Auditeur;
import com.qualiapproche.evaluation.entities.IdentifiantsEnTexte;
import com.qualiapproche.evaluation.entities.PlanAudit;
import com.qualiapproche.evaluation.enumeration.RoleVisa;
import com.qualiapproche.evaluation.repository.PlanAuditRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/** Qui ne peut pas tenir deux rôles sur un même audit, et qui le peut sous avertissement. */
class CumulsDeRolesTest {

    private final Audit audit = Audit.builder().reference("AUD-2026-060")
            .responsableEquipe(Auditeur.builder().utilisateurId("chef").build()).build();

    private static ActivitePlan activite(List<String> auditeurIds, List<String> auditesIds) {
        return ActivitePlan.builder().libelleActivite("Achats").auditeur("Awa Traoré").personnesAuditees("Awa Traoré")
                .auditeurIds(auditeurIds).personnesAuditeesIds(auditesIds).build();
    }

    @Test
    @DisplayName("Deux homonymes identifiés par leur compte passent ; sans compte, le nom tranche")
    void les_homonymes_se_distinguent_par_leur_compte() {
        assertThatCode(() -> CumulsDeRoles.refuserDansLePlan(audit, List.of(activite(List.of("awa-1"), List.of("awa-2")))))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> CumulsDeRoles.refuserDansLePlan(audit, List.of(activite(List.of("awa-1"), null))))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Un même compte est refusé sous deux noms différents, membre de l'équipe compris")
    void un_meme_compte_est_refuse() {
        ActivitePlan a = activite(List.of("awa-1"), List.of("awa-1"));
        a.setPersonnesAuditees("Mme Traoré");
        assertThatThrownBy(() -> CumulsDeRoles.refuserDansLePlan(audit, List.of(a))).hasMessageContaining("Mme Traoré");

        a.setPersonnesAuditeesIds(List.of("chef"));
        assertThatThrownBy(() -> CumulsDeRoles.refuserDansLePlan(audit, List.of(a))).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Au circuit : approuver son propre travail ou un rapport qui vous concerne se signale")
    void les_cumuls_du_circuit_se_signalent() {
        audit.setId(UUID.randomUUID());
        PlanAuditRepository plans = Mockito.mock(PlanAuditRepository.class);
        AnnoncesDeLAudit annonces = Mockito.mock(AnnoncesDeLAudit.class);
        PlanAudit plan = PlanAudit.builder().build();
        plan.getActivites().add(activite(null, List.of("magasinier")));
        when(plans.findByAuditId(audit.getId())).thenReturn(Optional.of(plan));
        when(annonces.idsDesPilotes(audit)).thenReturn(Set.of("pilote"));
        List<SignatureDto> visas = List.of(visa("chef", RoleVisa.REDIGE), visa("chef", RoleVisa.APPROUVE),
                visa("pilote", RoleVisa.VERIFIE), visa("magasinier", RoleVisa.VERIFIE), visa("dg", RoleVisa.APPROUVE));

        new CumulsDeRoles(plans, annonces).signaler(audit, visas);

        assertThat(visas.get(0).getAvertissement()).isNull();
        assertThat(visas.get(1).getAvertissement()).contains("propre travail");
        assertThat(visas.get(2).getAvertissement()).contains("le concerne");
        assertThat(visas.get(3).getAvertissement()).contains("le concerne");
        assertThat(visas.get(4).getAvertissement()).isNull();
    }

    private static SignatureDto visa(String qui, RoleVisa role) {
        return SignatureDto.builder().signataireId(qui).role(role).build();
    }

    @Test
    @DisplayName("Le motif ne s'exige que si le réglage le demande")
    void le_motif_s_exige_par_reglage() {
        assertThatCode(() -> new MotifDeModification(false).exiger(null, "L'audit")).doesNotThrowAnyException();
        assertThatCode(() -> new MotifDeModification(true).exiger("Report", "L'audit")).doesNotThrowAnyException();
        assertThatThrownBy(() -> new MotifDeModification(true).exiger(" ", "L'audit")).hasMessageContaining("pourquoi");
    }

    @Test
    @DisplayName("Les comptes se relisent comme ils s'écrivent")
    void les_comptes_se_relisent() {
        IdentifiantsEnTexte colonne = new IdentifiantsEnTexte();
        assertThat(colonne.convertToEntityAttribute(colonne.convertToDatabaseColumn(List.of("a", "b")))).containsExactly("a", "b");
        assertThat(colonne.convertToEntityAttribute(colonne.convertToDatabaseColumn(List.of()))).isEmpty();
    }
}
