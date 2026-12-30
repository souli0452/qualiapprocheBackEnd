package com.qualiapproche.planification.repository;

import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.planification.entities.ActionRisque;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** La sélection paginée des actions confiées : direction, responsable et statut en base. */
@DataJpaTest
class ActionDuRegistreSpecificationTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID AUTRE_DIRECTION = UUID.randomUUID();
    private static final UUID MOI = UUID.randomUUID();
    private static final UUID AUTRE = UUID.randomUUID();
    private static final UUID RISQUE = UUID.randomUUID();

    @Autowired
    private ActionRisqueRepository depot;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void preparer() {
        action("ACT-001", DIRECTION, MOI, StatutAction.A_REALISER, LocalDate.of(2026, 12, 20));
        action("ACT-002", DIRECTION, MOI, StatutAction.SOLDEE, LocalDate.of(2026, 12, 10));
        action("ACT-003", DIRECTION, MOI, StatutAction.BROUILLON, LocalDate.of(2026, 12, 30));
        action("ACT-004", DIRECTION, AUTRE, StatutAction.A_REALISER, LocalDate.of(2026, 12, 15));
        action("ACT-005", AUTRE_DIRECTION, MOI, StatutAction.A_REALISER, LocalDate.of(2026, 12, 15));
        em.flush();
    }

    @Test
    @DisplayName("Mes actions engagées de ma direction, propositions jamais engagées exclues")
    void miennes() {
        Page<ActionRisque> page = depot.findAll(
                ActionDuRegistreSpecification.miennes(DIRECTION, MOI),
                PageRequest.of(0, 20, Sort.by(Sort.Direction.ASC, "dateEcheance")));

        assertThat(page.getContent()).extracting(ActionRisque::getNumero)
                .containsExactly("ACT-002", "ACT-001");
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<ActionRisque> premiere = depot.findAll(
                ActionDuRegistreSpecification.miennes(DIRECTION, MOI),
                PageRequest.of(0, 1, Sort.by(Sort.Direction.ASC, "dateEcheance")));

        assertThat(premiere.getContent()).extracting(ActionRisque::getNumero).containsExactly("ACT-002");
        assertThat(premiere.getTotalElements()).isEqualTo(2);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    private void action(String numero, UUID directionId, UUID responsableId, StatutAction statut,
                        LocalDate echeance) {
        ActionRisque a = new ActionRisque();
        a.setNumero(numero);
        a.setIntitule("Action " + numero);
        a.setRisqueId(RISQUE);
        a.setDirectionId(directionId);
        a.setResponsableId(responsableId);
        a.setStatut(statut);
        a.setDateEcheance(echeance);
        em.persist(a);
    }
}
