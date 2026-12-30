package com.qualiapproche.workflow.repository;

import com.qualiapproche.workflow.model.Workflow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import static org.assertj.core.api.Assertions.assertThat;

/** La sélection paginée des circuits : la famille de ressources borne la sélection en base. */
@DataJpaTest
class WorkflowSpecificationTest {

    @Autowired
    private WorkflowRepository depot;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void preparer() {
        circuit("Validation standard", "DOCUMENT");
        circuit("Validation complète", "DOCUMENT");
        circuit("Circuit NC", "NON_CONFORMITE");
        em.flush();
    }

    @Test
    @DisplayName("La famille borne la sélection : les autres familles n'y figurent pas")
    void type() {
        Page<Workflow> page = depot.findAll(WorkflowSpecification.deType("DOCUMENT"),
                PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Workflow::getNom)
                .containsExactlyInAnyOrder("Validation standard", "Validation complète");
        assertThat(page.getTotalElements()).isEqualTo(2);
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<Workflow> premiere = depot.findAll(WorkflowSpecification.deType("DOCUMENT"),
                PageRequest.of(0, 1, Sort.by(Sort.Direction.ASC, "nom")));

        assertThat(premiere.getContent()).extracting(Workflow::getNom)
                .containsExactly("Validation complète");
        assertThat(premiere.getTotalElements()).isEqualTo(2);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    private Workflow circuit(String nom, String resourceType) {
        Workflow w = Workflow.builder().nom(nom).resourceType(resourceType).actif(true).build();
        return em.persist(w);
    }
}
